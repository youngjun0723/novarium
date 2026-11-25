package com.novarium.dorm.service;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.dorm.config.DormBalance;
import com.novarium.dorm.domain.DormLayout;
import com.novarium.dorm.domain.DormRoom;
import com.novarium.dorm.domain.FurniturePlacement;
import com.novarium.dorm.domain.Placement;
import com.novarium.dorm.domain.Size;
import com.novarium.dorm.dto.DormDtos.FurnitureView;
import com.novarium.dorm.dto.DormDtos.PlacementView;
import com.novarium.dorm.dto.DormDtos.RoomResponse;
import com.novarium.dorm.repository.DormRoomRepository;
import com.novarium.dorm.repository.FurniturePlacementRepository;
import com.novarium.inventory.domain.InventoryItem;
import com.novarium.inventory.repository.InventoryRepository;
import com.novarium.item.domain.Item;
import com.novarium.item.domain.ItemType;
import com.novarium.item.repository.ItemRepository;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기숙사 방 (docs/03 §8). 배치는 통째로 바꾸고(PUT), 클라이언트가 읽었던 version과 같을 때만 저장한다 — 탭 두 개에서 고치다 한쪽이 다른 쪽 변경을
 * 모르고 덮어쓰지 않게 (낙관적 락).
 *
 * <p>보유 확인과 저장 사이의 경쟁은 없다: 가구는 쓰거나 팔 수 없어 가방에서 줄지 않는다 (사기는 늘리기만).
 */
@Service
public class DormService {

  private final DormRoomRepository rooms;
  private final FurniturePlacementRepository placements;
  private final ItemRepository items;
  private final InventoryRepository inventory;
  private final StudentRepository students;
  private final DormBalance balance;

  public DormService(
      DormRoomRepository rooms,
      FurniturePlacementRepository placements,
      ItemRepository items,
      InventoryRepository inventory,
      StudentRepository students,
      DormBalance balance) {
    this.rooms = rooms;
    this.placements = placements;
    this.items = items;
    this.inventory = inventory;
    this.students = students;
    this.balance = balance;
  }

  /** 내 방. 처음이면 빈 방을 만든다 (version 0) */
  @Transactional
  public RoomResponse room(Long accountId) {
    Long studentId = studentId(accountId);
    return view(studentId, roomOf(studentId));
  }

  /**
   * 배치 저장. version 확인(409) → 검증(400) → version +1(조건부 UPDATE, 여기서 진 쪽도 409) → 배치 교체. 하나라도 실패하면 아무것도
   * 바뀌지 않는다.
   */
  @Transactional
  public RoomResponse save(Long accountId, long version, List<Placement> layout) {
    Long studentId = studentId(accountId);
    DormRoom room = roomOf(studentId);
    // 옛 화면이면 검증 에러보다 '다시 불러오라'가 먼저
    if (room.getVersion() != version) throw new BusinessException(ErrorCode.CONCURRENT_UPDATE);

    Map<String, Item> furniture = furniture();
    Map<String, Size> sizes =
        furniture.values().stream()
            .collect(Collectors.toMap(Item::getCode, i -> new Size(i.getWidth(), i.getHeight())));
    DormLayout.validate(balance.width(), balance.height(), layout, sizes, owned(studentId));

    if (rooms.bumpVersion(studentId, version) == 0) {
      throw new BusinessException(ErrorCode.CONCURRENT_UPDATE);
    }
    placements.deleteByRoom(room.getId());
    placements.saveAll(layout.stream().map(p -> FurniturePlacement.of(room.getId(), p)).toList());
    placements.flush();
    return view(studentId, roomOf(studentId));
  }

  private Long studentId(Long accountId) {
    return students
        .findByAccountId(accountId)
        .map(Student::getId)
        .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
  }

  /** 있으면 읽기만 한다. 없을 때만 upsert — 조회마다 INSERT를 보내면 MySQL에서 행 잠금·AUTO_INCREMENT를 쓸데없이 잡는다 (리뷰 반영) */
  private DormRoom roomOf(Long studentId) {
    return rooms
        .findByStudentId(studentId)
        .orElseGet(() -> {
          rooms.createIfAbsent(studentId);
          return rooms.findByStudentId(studentId).orElseThrow();
        });
  }

  private Map<String, Item> furniture() {
    return items.findByType(ItemType.FURNITURE).stream()
        .collect(Collectors.toMap(Item::getCode, Function.identity()));
  }

  /** 가진 가구 수 (가방 기준, 놓아도 줄지 않는다) */
  private Map<String, Integer> owned(Long studentId) {
    return inventory.findByStudentIdOrderByItemCode(studentId).stream()
        .filter(i -> i.getQuantity() > 0)
        .collect(Collectors.toMap(InventoryItem::getItemCode, InventoryItem::getQuantity));
  }

  private RoomResponse view(Long studentId, DormRoom room) {
    Map<String, Item> furniture = furniture();
    List<Placement> layout =
        placements.findByRoomIdOrderById(room.getId()).stream()
            .map(FurniturePlacement::toPlacement)
            .toList();
    List<PlacementView> placed =
        layout.stream()
            .map(p -> {
              Item i = furniture.get(p.itemCode());
              return new PlacementView(
                  p.itemCode(),
                  i.getName(),
                  p.x(),
                  p.y(),
                  p.rotation(),
                  i.getWidth(),
                  i.getHeight());
            })
            .toList();
    Map<String, Integer> placedCount = new TreeMap<>();
    for (Placement p : layout) placedCount.merge(p.itemCode(), 1, Integer::sum);
    List<FurnitureView> mine =
        new TreeMap<>(owned(studentId))
            .entrySet().stream()
                .filter(e -> furniture.containsKey(e.getKey()))
                .map(e -> {
                  Item i = furniture.get(e.getKey());
                  return new FurnitureView(
                      i.getCode(),
                      i.getName(),
                      i.getWidth(),
                      i.getHeight(),
                      i.getTheme(),
                      e.getValue(),
                      placedCount.getOrDefault(i.getCode(), 0));
                })
                .toList();
    return new RoomResponse(balance.width(), balance.height(), room.getVersion(), placed, mine);
  }
}

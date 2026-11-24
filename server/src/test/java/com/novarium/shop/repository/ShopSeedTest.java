package com.novarium.shop.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.novarium.item.domain.Item;
import com.novarium.item.domain.ItemType;
import com.novarium.item.repository.ItemRepository;
import com.novarium.shop.domain.ShopItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** Flyway 시드(V9)가 docs/03-시스템설계.md §7 표와 같은지 확인한다. 문서를 고치면 이 표도 같이 고친다. 가구는 M7-5 */
@SpringBootTest
@Transactional
class ShopSeedTest {

  @Autowired ItemRepository items;
  @Autowired ShopItemRepository shopItems;
  @Autowired ShopRepository shops;

  @ParameterizedTest(name = "{0}")
  @CsvSource({
    // code, name, type, price, healHp, healMp, magBonus, reqLevel, reqYear
    "HP_POTION,        체력 물약,   CONSUMABLE,  20, 50,  0,  0,  1, 1",
    "MP_POTION,        마력 물약,   CONSUMABLE,  30,  0, 20,  0,  1, 1",
    "STAFF_APPRENTICE, 견습 지팡이, STAFF,       80,  0,  0,  3,  1, 1",
    "STAFF_OAK,        참나무 지팡이, STAFF,     250,  0,  0,  6,  5, 1",
    "STAFF_STARLIGHT,  별빛 지팡이, STAFF,      600,  0,  0, 10, 10, 2",
    "PET_FOOD,         펫 먹이,     FOOD,        15,  0,  0,  0,  1, 1"
  })
  void 아이템(
      String code,
      String name,
      ItemType type,
      int price,
      int healHp,
      int healMp,
      int magBonus,
      int reqLevel,
      int reqYear) {
    Item item = items.findById(code).orElseThrow();
    assertThat(item.getName()).isEqualTo(name);
    assertThat(item.getType()).isEqualTo(type);
    assertThat(item.getPrice()).isEqualTo(price);
    assertThat(item.getHealHp()).isEqualTo(healHp);
    assertThat(item.getHealMp()).isEqualTo(healMp);
    assertThat(item.getMagBonus()).isEqualTo(magBonus);
    assertThat(item.getReqLevel()).isEqualTo(reqLevel);
    assertThat(item.getReqYear()).isEqualTo(reqYear);
    assertThat(items.count()).isEqualTo(6);
  }

  @Test
  void 마을_상점은_지팡이와_물약_돌봄소는_먹이만_판다() {
    assertThat(shops.count()).isEqualTo(3);
    String forge = "STAFF_APPRENTICE,STAFF_OAK,STAFF_STARLIGHT,HP_POTION,MP_POTION";
    assertThat(codes("EMBER_FORGE")).isEqualTo(forge);
    assertThat(codes("FROST_WORKSHOP")).isEqualTo(forge);
    assertThat(codes("NURSERY")).as("알은 무료 입양 (2026-11-24 결정)").isEqualTo("PET_FOOD");
  }

  private String codes(String shop) {
    return String.join(
        ",",
        shopItems.findByShopCodeOrderBySortOrder(shop).stream()
            .map(ShopItem::getItemCode)
            .toList());
  }
}

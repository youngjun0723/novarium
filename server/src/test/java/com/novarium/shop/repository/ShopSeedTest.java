package com.novarium.shop.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.novarium.item.domain.Item;
import com.novarium.item.domain.ItemTheme;
import com.novarium.item.domain.ItemType;
import com.novarium.item.repository.ItemRepository;
import com.novarium.shop.domain.ShopItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** Flyway 시드(V9·V13)가 docs/03-시스템설계.md §7·§8 표와 같은지 확인한다. 문서를 고치면 이 표도 같이 고친다 */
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
    assertThat(item.getWidth()).as("가구가 아니면 1×1").isEqualTo(1);
    assertThat(item.getHeight()).isEqualTo(1);
    assertThat(item.getTheme()).isEqualTo(ItemTheme.COMMON);
    assertThat(items.count()).isEqualTo(22);
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
    // code, name, width, height, price, theme (2026-11-25 결정)
    "BED,          침대,        1, 2, 120, COMMON",
    "DESK,         책상,        2, 1,  80, COMMON",
    "CHAIR,        의자,        1, 1,  30, COMMON",
    "BOOKSHELF,    책장,        1, 1,  70, COMMON",
    "PLANT,        화분,        1, 1,  25, COMMON",
    "RUG,          러그,        2, 2,  60, COMMON",
    "LAMP,         램프,        1, 1,  40, COMMON",
    "CURTAIN,      창문 커튼,   1, 1,  35, COMMON",
    "WARDROBE,     옷장,        1, 1,  90, COMMON",
    "CRYSTAL_BALL, 수정구 장식, 1, 1, 100, COMMON",
    "STAR_MOBILE,  별 모빌,     1, 1,  50, COMMON",
    "SOFA,         소파,        2, 1, 110, COMMON",
    "FLAG_FIRE,    불 깃발,     1, 1,  45, FIRE",
    "FLAG_FROST,   서리 깃발,   1, 1,  45, FROST",
    "FLAG_NATURE,  나무 깃발,   1, 1,  45, NATURE",
    "FLAG_STORM,   폭풍 깃발,   1, 1,  45, STORM"
  })
  void 가구(String code, String name, int width, int height, int price, ItemTheme theme) {
    Item item = items.findById(code).orElseThrow();
    assertThat(item.getType()).isEqualTo(ItemType.FURNITURE);
    assertThat(item.getName()).isEqualTo(name);
    assertThat(item.getWidth()).isEqualTo(width);
    assertThat(item.getHeight()).isEqualTo(height);
    assertThat(item.getPrice()).isEqualTo(price);
    assertThat(item.getTheme()).isEqualTo(theme);
    assertThat(items.findByType(ItemType.FURNITURE)).hasSize(16);
  }

  @Test
  void 마을_상점은_지팡이_물약_그_마을_깃발_돌봄소는_먹이_가구점은_나머지_가구() {
    assertThat(shops.count()).isEqualTo(4);
    String forge = "STAFF_APPRENTICE,STAFF_OAK,STAFF_STARLIGHT,HP_POTION,MP_POTION";
    assertThat(codes("EMBER_FORGE")).isEqualTo(forge + ",FLAG_FIRE");
    assertThat(codes("FROST_WORKSHOP")).isEqualTo(forge + ",FLAG_FROST");
    assertThat(codes("ROSALYN_FURNITURE"))
        .isEqualTo(
            "BED,DESK,CHAIR,BOOKSHELF,PLANT,RUG,LAMP,CURTAIN,WARDROBE,CRYSTAL_BALL,STAR_MOBILE,SOFA,"
                + "FLAG_NATURE,FLAG_STORM");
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

package com.novarium.inventory.dto;

import com.novarium.item.domain.ItemType;

/** 보유 아이템 한 종류 (아이템 이름·종류 포함) */
public record InventoryResponse(String itemCode, String name, ItemType type, int quantity) {}

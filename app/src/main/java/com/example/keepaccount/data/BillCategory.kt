package com.example.keepaccount.data

data class BillCategory(
    val id: Int,
    val name: String,
    val type: BillType,
    val iconIndex: Int = 0,
    val isActive: Boolean = true,
    val isBuiltIn: Boolean = true,
)

object DefaultCategories {
    const val UNKNOWN_ID = 0

    val expense = listOf(
        BillCategory(1, "餐饮", BillType.EXPENSE, 0),
        BillCategory(2, "交通", BillType.EXPENSE, 1),
        BillCategory(3, "购物", BillType.EXPENSE, 2),
        BillCategory(4, "生活缴费", BillType.EXPENSE, 3),
        BillCategory(5, "医疗", BillType.EXPENSE, 4),
        BillCategory(6, "服饰", BillType.EXPENSE, 5),
        BillCategory(7, "娱乐", BillType.EXPENSE, 6),
        BillCategory(8, "服务", BillType.EXPENSE, 7),
        BillCategory(9, "教育", BillType.EXPENSE, 8),
        BillCategory(10, "运动", BillType.EXPENSE, 9),
        BillCategory(11, "旅行", BillType.EXPENSE, 10),
        BillCategory(12, "宠物", BillType.EXPENSE, 11),
        BillCategory(13, "保险", BillType.EXPENSE, 12),
        BillCategory(14, "公益", BillType.EXPENSE, 13),
    )

    val income = listOf(
        BillCategory(101, "工资", BillType.INCOME, 14),
        BillCategory(102, "奖金", BillType.INCOME, 15),
        BillCategory(103, "退款", BillType.INCOME, 16),
        BillCategory(104, "投资", BillType.INCOME, 17),
        BillCategory(105, "其他", BillType.INCOME, 18),
    )

    val all = expense + income
    private val byId = all.associateBy { it.id }
    private val byName = all.associateBy { it.name }

    fun nameOf(id: Int): String = byId[id]?.name ?: "未知分类"

    fun idOf(name: String): Int = byName[name]?.id ?: UNKNOWN_ID

    fun categoryOf(id: Int): BillCategory? = byId[id]
}

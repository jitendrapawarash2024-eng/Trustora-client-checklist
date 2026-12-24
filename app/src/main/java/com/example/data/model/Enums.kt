package com.example.data.model

enum class EmployeeRating(val label: String, val score: Int) {
    BAD("Bad", 1),
    NORMAL("Normal", 2),
    GOOD("Good", 3),
    BETTER("Better", 4),
    BEST("Best", 5);

    companion object {
        fun fromString(value: String?): EmployeeRating {
            return entries.firstOrNull {
                it.name.equals(value?.trim(), ignoreCase = true) ||
                    it.label.equals(value?.trim(), ignoreCase = true)
            } ?: NORMAL
        }
    }
}

enum class OrderStatus(val label: String) {
    NOW("NOW"),
    COMPLETE("COMPLETE"),
    CANCELLED("CANCELLED"),
    UNCOMPLETE("UNCOMPLETE");

    companion object {
        fun fromString(value: String?): OrderStatus? {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
        }
    }
}

object AgencyCatalogs {
    val defaultCategories = listOf(
        "Cook",
        "Security Guard",
        "Housekeeper",
        "Cleaner",
        "Gardener",
        "Electrician",
        "Plumber",
        "Waiter",
        "Driver",
        "Receptionist",
        "Supervisor",
        "Helper"
    )

    val clientTypes = listOf(
        "Hotel",
        "Resort",
        "Restaurant",
        "Hospital",
        "Office",
        "Residence",
        "Banquet / Event",
        "Other"
    )

    val genderOptions = listOf("Male", "Female", "Other")

    val quickDurationDays = listOf(1, 3, 7, 14, 30)
}

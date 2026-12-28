package com.ideasapp.domain.model

enum class FolderKind(val displayName: String, val defaultKeywords: String, val defaultSortOrder: Int) {
    IDEAS("Ideas", "idea,new idea,concept,brainstorm,creative,feature,proposal,pitch,what if,innovation", 0),
    ACTIONS("Actions", "action,call,email,message,send,meet,schedule,follow up,reach out,discuss,contact,ping,text", 1),
    TODOS("To-Dos", "todo,to-do,to do,task,buy,pay,finish,complete,submit,fix,update,check,prepare,review,book,order,renew,clean", 2),
    LATER("Later", "later,someday,maybe,parked,backlog,future,eventually,thought,remember,note,keep in mind,long term", 3),
    CUSTOM("Custom", "", 10);

    companion object {
        val defaultFolders = listOf(IDEAS, ACTIONS, TODOS, LATER)

        fun fromString(value: String?): FolderKind =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: CUSTOM
    }
}

enum class EntryStatus(val displayName: String) {
    OPEN("Open"),
    DONE("Done"),
    ARCHIVED("Archived");

    companion object {
        fun fromString(value: String?): EntryStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: OPEN
    }
}

enum class DateBucket(val displayName: String, val shortLabel: String) {
    NONE("No Date", "No Date"),
    EXACT("Exact Date", "Date"),
    TODAY("Today", "Today"),
    TOMORROW("Tomorrow", "Tomorrow"),
    THIS_WEEK("This Week", "This Week"),
    NEXT_WEEK("Next Week", "Next Week"),
    THIS_MONTH("This Month", "This Month"),
    NEXT_MONTH("Next Month", "Next Month"),
    THIS_QUARTER("This Quarter", "This Qtr"),
    NEXT_QUARTER("Next Quarter", "Next Qtr"),
    AFTER_NEXT_QUARTER("After Next Quarter", "After Next Qtr");

    companion object {
        val quickPickerOrder = listOf(
            TODAY,
            TOMORROW,
            THIS_WEEK,
            NEXT_WEEK,
            THIS_MONTH,
            NEXT_MONTH,
            THIS_QUARTER,
            NEXT_QUARTER,
            AFTER_NEXT_QUARTER,
            EXACT,
            NONE
        )

        fun fromString(value: String?): DateBucket =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NONE
    }
}

enum class ClassifierTier(val displayName: String) {
    LOCAL("Local"),
    GEMINI("Gemini AI"),
    MANUAL("Manual");

    companion object {
        fun fromString(value: String?): ClassifierTier =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: LOCAL
    }
}

enum class WeekEndDay(val displayName: String, val javaDayOfWeekValue: Int) {
    SUNDAY("Sunday", 7),
    FRIDAY("Friday", 5);

    companion object {
        fun fromString(value: String?): WeekEndDay =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SUNDAY
    }
}

enum class EnglishLocale(val bcp47: String, val displayName: String) {
    EN_IN("en-IN", "English (India)"),
    EN_US("en-US", "English (US)"),
    EN_GB("en-GB", "English (UK)");

    companion object {
        fun fromString(value: String?): EnglishLocale =
            entries.firstOrNull { it.bcp47.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: EN_IN
    }
}

enum class GeminiModel(val modelId: String, val displayName: String, val description: String) {
    FLASH_LITE("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "Fastest & lowest cost (recommended)"),
    FLASH("gemini-3.8-flash", "Gemini 3.8 Flash", "Smarter for messy multi-thought notes");

    companion object {
        fun fromId(value: String?): GeminiModel =
            entries.firstOrNull { it.modelId.equals(value, ignoreCase = true) } ?: FLASH_LITE
    }
}

enum class ScheduleFilter(val displayName: String) {
    ALL("All"),
    OVERDUE("Overdue"),
    TODAY("Today"),
    TOMORROW("Tomorrow"),
    THIS_WEEK("This Week"),
    NEXT_WEEK("Next Week"),
    THIS_MONTH("This Month"),
    NEXT_MONTH("Next Month"),
    THIS_QUARTER("This Quarter"),
    NEXT_QUARTER("Next Quarter"),
    AFTER_NEXT_QUARTER("After Next Qtr"),
    NO_DATE("No Date")
}

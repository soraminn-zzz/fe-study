package io.github.soraminnzzz.studyscope.data

/** 基本情報の分野。DB には [code] を保存する（表示名を変えてもデータは変わらない）。 */
enum class Category(val code: String, val label: String, val subject: String) {
    TECHNOLOGY("tech", "テクノロジ", "科目A"),
    MANAGEMENT("mgmt", "マネジメント", "科目A"),
    STRATEGY("strategy", "ストラテジ", "科目A"),
    ALGORITHM("algo", "アルゴリズム", "科目B"),
    SECURITY("security", "情報セキュリティ", "科目B");

    companion object {
        fun fromCode(code: String): Category = entries.firstOrNull { it.code == code } ?: TECHNOLOGY
    }
}

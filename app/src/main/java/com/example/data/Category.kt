package com.example.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class TransactionType {
    EXPENSE, INCOME
}

/**
 * Built-in categories.
 *
 * IMPORTANT: Never rename an enum constant — [name] is the DB primary key stored in
 * transactions, budgets, and custom_categories.  To change what the user sees, update
 * [displayName] only.
 *
 * Icons shown here are the defaults used when the user has NOT customised the category.
 * They must match the corresponding key in [CategoryResolver.getIconFromIconName] so that
 * the icon picker pre-selects the right icon when the user opens the edit dialog.
 */
enum class ExpenseCategory(
    val displayName: String,
    val icon: ImageVector,
    val color: Color,
    val type: String = "EXPENSE"
) {
    // ── Expense ──────────────────────────────────────────────────────────────
    FOOD("Food",                       Icons.Default.Restaurant,      Color(0xFFFF9100)),
    SHOPPING("Shopping",               Icons.Default.ShoppingBag,     Color(0xFFF50057)),
    TRANSPORT("Transport",             Icons.Default.LocalTaxi,       Color(0xFF40C4FF)),
    BILLS("Bills & Utilities",         Icons.AutoMirrored.Filled.ReceiptLong,     Color(0xFFE040FB)),
    ENTERTAINMENT("Entertainment",     Icons.Default.LocalPlay,       Color(0xFFFF3D00)),
    HEALTHCARE("Healthcare",           Icons.Default.MedicalServices, Color(0xFF00ACC1)),
    EDUCATION("Education",             Icons.Default.School,          Color(0xFF1DE9B6)),
    OTHERS("Others / Misc",            Icons.Default.Category,        Color(0xFF607D8B)),
    CAR("Car",                         Icons.Default.DirectionsCar,   Color(0xFF3D5AFE)),
    ELECTRONICS("Electronics",         Icons.Default.Devices,         Color(0xFF7C4DFF)),
    INSURANCE("Insurance",             Icons.Default.Security,        Color(0xFFFF4081)),
    SOCIAL("Social",                   Icons.Default.Group,           Color(0xFF00E5FF)),
    TAX("Tax",                         Icons.Default.Percent,         Color(0xFF795548)),
    SPORT("Sport",                     Icons.Default.SportsSoccer,    Color(0xFF76FF03)),
    GYM("Gym",                         Icons.Default.FitnessCenter,   Color(0xFF455A64)),
    RECHARGE("Recharge",               Icons.Default.Smartphone,      Color(0xFF536DFE)),
    DEBT("Debt",                       Icons.Default.CreditCard,      Color(0xFFD50000)),
    LOAN_EMI("Loan / EMI",              Icons.Default.CreditScore,     Color(0xFFFF5722)),
    LEND("Lend",                       Icons.Default.CallMade,        Color(0xFFFFA000)),
    FUEL("Fuel",                       Icons.Default.LocalGasStation, Color(0xFFBF360C)),
    CLOTHES("Clothes",                 Icons.Default.Checkroom,       Color(0xFFC51162)),
    SHOES("Shoes & Footwear",          Icons.AutoMirrored.Filled.DirectionsRun,   Color(0xFF651FFF)),
    FRUITS("Fruits & Veggies",         Icons.Default.Eco,             Color(0xFF00E676)),
    NON_VEG("Non Veg",                 Icons.Default.SetMeal,         Color(0xFFBF360C)),
    EGGS("Eggs",                       Icons.Default.Egg,             Color(0xFFFFD700)),
    TRAVEL("Travel",                   Icons.Default.Flight,          Color(0xFF651FFF)),
    BIKE("Bike",                       Icons.Default.TwoWheeler,      Color(0xFFFF9100)),
    REPAIR("Repair & Maintenance",     Icons.Default.Build,           Color(0xFF6D4C41)),
    GIFTING_FRIENDS("Gifts",           Icons.Default.CardGiftcard,    Color(0xFFFF4081)),
    ONLINE_SHOPPING("Online Shopping", Icons.Default.Laptop,          Color(0xFF00ACC1)),
    INVESTMENT("Investment",           Icons.AutoMirrored.Filled.TrendingUp,      Color(0xFF3D5AFE)),
    MUTUAL_FUND("Mutual Fund",         Icons.Default.AccountBalance,  Color(0xFF1DE9B6)),
    ETF("ETF",                         Icons.Default.BarChart,        Color(0xFF40C4FF)),
    RENT("Rent",                       Icons.Default.Home,            Color(0xFFD500F9)),
    COOKING("Cook",                    Icons.Default.Kitchen,         Color(0xFFFF6E40)),
    GROCERIES("Groceries",             Icons.Default.ShoppingCart,    Color(0xFF00E676)),
    SOFT_HOT_DRINKS("Cafe",            Icons.Default.LocalCafe,     Color(0xFF8D6E63)),
    BEAUTY("Grooming",                 Icons.Default.Spa,             Color(0xFF1DE9B6)),
    PARKING_TOLLS("Parking & Tolls",   Icons.Default.LocalParking,    Color(0xFF546E7A)),
    DONATION("Donation",     Icons.Default.VolunteerActivism, Color(0xFF00FFFB)),
    VACATION("Vacation",               Icons.Default.BeachAccess,     Color(0xFF3949AB)),

    // ── Income ───────────────────────────────────────────────────────────────
    SALARY("Salary",                   Icons.Default.AttachMoney,     Color(0xFF00C853), "INCOME"),
    PROVIDENT_FUND("Provident Fund",   Icons.Default.AccountBalance,  Color(0xFF7C4DFF), "INCOME"),
    CASHBACK("Cashback",               Icons.Default.Redeem,          Color(0xFFFF9800), "INCOME"),
    COUPONS("Coupons",                 Icons.Default.CardGiftcard,    Color(0xFFFF5722), "INCOME"),
    GRANTS("Grants",                   Icons.Default.Handshake,       Color(0xFF00C853), "INCOME"),
    REFUNDS("Refunds",                 Icons.Default.Cached,          Color(0xFF00E5FF), "INCOME"),
    RENTAL("Rental",                   Icons.Default.Domain,          Color(0xFF651FFF), "INCOME"),
    SALE("Sale",                       Icons.Default.Storefront,      Color(0xFF6D4C41), "INCOME"),
    REWARDS("Rewards",                 Icons.Default.MilitaryTech,    Color(0xFF76FF03), "INCOME"),
    COINS("Coins",                     Icons.Default.Savings,         Color(0xFFD500F9), "INCOME"),
    UPI("UPI",                         Icons.Default.QrCode,          Color(0xFF40C4FF), "INCOME"),
    BORROWED_MONEY("Repayment",        Icons.Default.CallReceived,    Color(0xFF00E676), "INCOME"),
    INTEREST("Interest",               Icons.Default.ShowChart,       Color(0xFF00E5FF), "INCOME"),
    REIMBURSEMENT("Reimbursement",     Icons.Default.CurrencyExchange, Color(0xFFFF1744), "INCOME"),
    DIVIDEND("Dividend",               Icons.Default.Paid,            Color(0xFF651FFF), "INCOME"),
    INCOME_OTHERS("Other Income",       Icons.Default.Category,        Color(0xFF607D8B), "INCOME");

    companion object {
        /**
         * Look up a category by its DB key (case-insensitive).
         * Handles the legacy "INCOME" type string; falls back to [OTHERS] for unknown names.
         */
        fun fromString(name: String): ExpenseCategory =
            if (name.equals("INCOME", ignoreCase = true)) SALARY
            else entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: OTHERS
    }
}

/**
 * A unified view of a category, whether it comes from the built-in enum or a user
 * customisation stored in the database.
 *
 * [name]        — stable DB key; for built-in overrides this is always the enum constant name
 *                 (e.g. "GROCERIES"), never a drifted display-name variant like "Groceries".
 * [displayName] — human-readable label shown in the UI.
 * [isCustom]    — true when backed by a [CustomCategory] DB row.
 * [customId]    — primary key of that row (0 for pure built-in entries).
 */
data class DisplayCategory(
    val name: String,
    val displayName: String,
    val icon: ImageVector,
    val color: Color,
    val isCustom: Boolean = false,
    val customId: Int = 0,
    val type: String = "EXPENSE"
)

/**
 * Single source of truth for turning raw DB data into [DisplayCategory] objects.
 *
 * Precedence rule (highest to lowest):
 *   1. A non-hidden [CustomCategory] row whose name matches (case-insensitive) → custom icon/color
 *   2. A matching [ExpenseCategory] enum constant → built-in icon/color
 *   3. Fallback placeholder (grey "Category" icon)
 *
 * The canonical [DisplayCategory.name] is ALWAYS the enum constant name for built-in
 * categories (even when a custom override exists), preventing key drift in budgets and
 * transactions.
 */
object CategoryResolver {

    // ── Icon name → vector mapping ────────────────────────────────────────────
    //
    // Every key in [suitableIconsList] (MainActivity) must have an entry here.
    // Multiple aliases for the same icon are supported (e.g. "shoes" and "directionsrun"
    // both resolve to DirectionsRun).
    //
    fun getIconFromIconName(name: String): ImageVector {
        return when (name.split(":").first().lowercase().trim()) {
            // Dining / food
            "restaurant"        -> Icons.Default.Restaurant
            "fastfood"          -> Icons.Default.Fastfood
            "outside_food"      -> Icons.Default.Fastfood
            "coffee"            -> Icons.Default.LocalCafe
            "localcafe"         -> Icons.Default.LocalCafe
            "soft_hot_drinks"   -> Icons.Default.LocalCafe
            "kitchen"           -> Icons.Default.Kitchen
            "cooking"           -> Icons.Default.Kitchen
            "shoppingcart"      -> Icons.Default.ShoppingCart
            "groceries"         -> Icons.Default.ShoppingCart
            "fruits"            -> Icons.Default.WaterDrop   // matches suitableIconsList
            "waterdrop"         -> Icons.Default.WaterDrop
            "eco"               -> Icons.Default.Eco
            "localbar"          -> Icons.Default.LocalBar
            "drinks"            -> Icons.Default.LocalBar

            // Shopping / retail
            "shoppingbag"       -> Icons.Default.ShoppingBag
            "shopping"          -> Icons.Default.ShoppingBag
            "checkroom"         -> Icons.Default.Checkroom
            "clothes"           -> Icons.Default.Checkroom
            "directionsrun"     -> Icons.AutoMirrored.Filled.DirectionsRun
            "shoes"             -> Icons.AutoMirrored.Filled.DirectionsRun  // matches suitableIconsList
            "laptop"            -> Icons.Default.Laptop
            "online_shopping"   -> Icons.Default.Laptop

            // Transport
            "localtaxi"         -> Icons.Default.LocalTaxi
            "transport"         -> Icons.Default.LocalTaxi
            "cab"               -> Icons.Default.LocalTaxi
            "directionscar"     -> Icons.Default.DirectionsCar
            "car"               -> Icons.Default.DirectionsCar
            "twowheeler"        -> Icons.Default.TwoWheeler
            "bike"              -> Icons.Default.TwoWheeler
            "flight"            -> Icons.Default.Flight
            "travel"            -> Icons.Default.Flight
            "airportshuttle"    -> Icons.Default.AirportShuttle
            "transportation"    -> Icons.Default.AirportShuttle
            "localgasstation"   -> Icons.Default.LocalGasStation
            "fuel"              -> Icons.Default.LocalGasStation

            // Home / utilities
            "home"              -> Icons.Default.Home
            "rent"              -> Icons.Default.Home
            "receiptlong"       -> Icons.AutoMirrored.Filled.ReceiptLong
            "bills"             -> Icons.AutoMirrored.Filled.ReceiptLong
            "smartphone"        -> Icons.Default.Smartphone
            "recharge"          -> Icons.Default.Smartphone
            "bolt"              -> Icons.Default.Bolt

            // Health / wellness
            "medicalservices"   -> Icons.Default.MedicalServices
            "healthcare"        -> Icons.Default.MedicalServices
            "localpharmacy"     -> Icons.Default.LocalPharmacy
            "pharmacy"          -> Icons.Default.LocalPharmacy
            "fitnesscenter"     -> Icons.Default.FitnessCenter
            "fitness"           -> Icons.Default.FitnessCenter
            "gym"               -> Icons.Default.FitnessCenter
            "spa"               -> Icons.Default.Spa
            "beauty"            -> Icons.Default.Spa

            // Finance / money
            "attachmoney"       -> Icons.Default.AttachMoney
            "salary"            -> Icons.Default.AttachMoney
            "creditcard"        -> Icons.Default.CreditCard
            "debt"              -> Icons.Default.CreditCard
            "creditscore"       -> Icons.Default.CreditScore
            "loan_emi"          -> Icons.Default.CreditScore
            "callmade"          -> Icons.Default.CallMade
            "lend"              -> Icons.Default.CallMade
            "callreceived"      -> Icons.Default.CallReceived
            "borrowed_money"    -> Icons.Default.CallReceived
            "payments"          -> Icons.Default.Payments
            "pocket_money"      -> Icons.Default.Payments
            "savings"           -> Icons.Default.Savings
            "coins"             -> Icons.Default.Savings
            "trendindup"        -> Icons.AutoMirrored.Filled.TrendingUp
            "investment"        -> Icons.AutoMirrored.Filled.TrendingUp
            "accountbalance"    -> Icons.Default.AccountBalance
            "mutual_fund"       -> Icons.Default.AccountBalance
            "provident_fund"    -> Icons.Default.AccountBalance
            "barchart"          -> Icons.Default.BarChart
            "etf"               -> Icons.Default.BarChart
            "payment"           -> Icons.Default.Payment
            "swapvert"          -> Icons.Default.SwapVert

            // Rewards / cashback
            "redeem"            -> Icons.Default.Redeem
            "cashback"          -> Icons.Default.Redeem
            "cached"            -> Icons.Default.Cached
            "refunds"           -> Icons.Default.Cached
            "militarytech"      -> Icons.Default.MilitaryTech
            "rewards"           -> Icons.Default.MilitaryTech
            "emojievents"       -> Icons.Default.EmojiEvents
            "awards"            -> Icons.Default.EmojiEvents

            // Business / income
            "storefront"        -> Icons.Default.Storefront
            "sale"              -> Icons.Default.Storefront
            "domain"            -> Icons.Default.Domain
            "rental"            -> Icons.Default.Domain
            "handshake"         -> Icons.Default.Handshake
            "grants"            -> Icons.Default.Handshake
            "work"              -> Icons.Default.Work
            "qrcode"            -> Icons.Default.QrCode
            "upi"               -> Icons.Default.QrCode
            "income_others"     -> Icons.Default.Category
            "showchart"         -> Icons.Default.ShowChart
            "interest"          -> Icons.Default.ShowChart
            "currencyexchange"  -> Icons.Default.CurrencyExchange
            "reimbursement"     -> Icons.Default.CurrencyExchange
            "paid"              -> Icons.Default.Paid
            "dividend"          -> Icons.Default.Paid

            // Entertainment / lifestyle
            "localplay"         -> Icons.Default.LocalPlay
            "entertainment"     -> Icons.Default.LocalPlay
            "movie"             -> Icons.Default.Movie
            "musicnote"         -> Icons.Default.MusicNote
            "music"             -> Icons.Default.MusicNote
            "hotel"             -> Icons.Default.Hotel
            "beachaccess"       -> Icons.Default.BeachAccess
            "vacation"          -> Icons.Default.BeachAccess
            "celebration"       -> Icons.Default.Celebration
            "party"             -> Icons.Default.Celebration
            "cake"              -> Icons.Default.Cake
            "birthday"          -> Icons.Default.Cake
            "fireplace"         -> Icons.Default.Fireplace
            "campfire"          -> Icons.Default.Fireplace
            "sportssoccer"      -> Icons.Default.SportsSoccer
            "sport"             -> Icons.Default.SportsSoccer

            // People / social
            "group"             -> Icons.Default.Group
            "social"            -> Icons.Default.Group
            "childcare"         -> Icons.Default.ChildCare
            "children"          -> Icons.Default.ChildCare
            "pets"              -> Icons.Default.Pets
            "pet"               -> Icons.Default.Pets
            "cardgiftcard"      -> Icons.Default.CardGiftcard
            "gift"              -> Icons.Default.CardGiftcard
            "gifting_friends"   -> Icons.Default.CardGiftcard
            "coupons"           -> Icons.Default.CardGiftcard

            // Education / misc
            "school"            -> Icons.Default.School
            "education"         -> Icons.Default.School
            "percent"           -> Icons.Default.Percent
            "tax"               -> Icons.Default.Percent
            "security"          -> Icons.Default.Security
            "insurance"         -> Icons.Default.Security
            "devices"           -> Icons.Default.Devices
            "electronics"       -> Icons.Default.Devices
            "build"             -> Icons.Default.Build
            "maintenance"       -> Icons.Default.Build
            "repair"            -> Icons.Default.Build
            "category"          -> Icons.Default.Category
            "others"            -> Icons.Default.Category

            // Food additions
            "setmeal"           -> Icons.Default.SetMeal
            "non_veg"           -> Icons.Default.SetMeal
            "egg"               -> Icons.Default.Egg
            "eggs"              -> Icons.Default.Egg

            // Donations / new additions
            "volunteeractivism" -> Icons.Default.VolunteerActivism
            "donation"          -> Icons.Default.VolunteerActivism
            "localparking"      -> Icons.Default.LocalParking
            "parking"           -> Icons.Default.LocalParking
            "wifi"              -> Icons.Default.Wifi
            "locallaundryservice" -> Icons.Default.LocalLaundryService
            "laundry"           -> Icons.Default.LocalLaundryService
            "contentcut"        -> Icons.Default.ContentCut
            "salon"             -> Icons.Default.ContentCut
            "menubook"          -> Icons.Default.MenuBook
            "book"              -> Icons.Default.MenuBook
            "directionsbus"     -> Icons.Default.DirectionsBus
            "bus"               -> Icons.Default.DirectionsBus
            "weekend"           -> Icons.Default.Weekend
            "furniture"         -> Icons.Default.Weekend
            "sportsesports"     -> Icons.Default.SportsEsports
            "gaming"            -> Icons.Default.SportsEsports
            "icecream"          -> Icons.Default.Icecream
            "localflorist"      -> Icons.Default.LocalFlorist
            "flowers"           -> Icons.Default.LocalFlorist
            "accountbalancewallet" -> Icons.Default.AccountBalanceWallet
            "wallet"            -> Icons.Default.AccountBalanceWallet

            else                -> Icons.Default.Category
        }
    }

    /**
     * Resolve a single category DB key to a [DisplayCategory].
     *
     * The returned [DisplayCategory.name] is always the canonical enum key for built-in
     * categories (e.g. "GROCERIES"), even when the custom override stored a different casing.
     */
    fun resolve(name: String, customList: List<CustomCategory>): DisplayCategory {

        // Look for a visible (non-hidden) custom entry whose name matches
        val custom = customList.firstOrNull {
            it.name.equals(name, ignoreCase = true) &&
                !it.iconName.startsWith("hidden:") &&
                it.iconName != "hidden"
        }
        if (custom != null) {
            // Must resolve canonicalEnumName here exactly like getAll() does — otherwise
            // buildFromCustom() defaults it to null, which makes it take the "pure custom
            // addition" branch even for a standard-category override, showing the RAW
            // stored key (e.g. "DEBT") as the display name instead of falling back to the
            // enum's proper display name ("Debt"). This was the cause of standard categories
            // showing their uppercase DB key once they'd ever been customized (icon/color
            // only, no rename).
            val standardMatch = ExpenseCategory.entries.firstOrNull { it.name.equals(custom.name, ignoreCase = true) }
            return buildFromCustom(custom, canonicalEnumName = standardMatch?.name)
        }

        // Fall through to built-in
        val standard = ExpenseCategory.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
        if (standard != null) {
            return DisplayCategory(
                name = standard.name,
                displayName = standard.displayName,
                icon = standard.icon,
                color = standard.color,
                type = standard.type
            )
        }

        // Unknown name — show a generic placeholder
        return DisplayCategory(
            name = name,
            displayName = name,
            icon = Icons.Default.Category,
            color = Color(0xFF607D8B)
        )
    }

    /**
     * Build the full, deduplicated list of selectable categories.
     *
     * Key behaviours:
     * - Built-in categories appear in enum declaration order.
     * - A custom override of a built-in replaces it **in the same position** in the list,
     *   applying the user's icon/color while keeping the canonical enum key as [DisplayCategory.name].
     * - Brand-new user-created categories (no matching enum entry) are appended at the end.
     * - Categories hidden by the user (iconName = "hidden:…") are excluded.
     * - The list is guaranteed to have no duplicate names (case-insensitive).
     */
    fun getAll(customList: List<CustomCategory>): List<DisplayCategory> {
        // Collect names that have been explicitly hidden
        val hiddenKeys = customList
            .filter { it.iconName.startsWith("hidden:") || it.iconName == "hidden" }
            .map { it.name.lowercase() }
            .toSet()

        // Build a map: canonical-enum-key (lowercase) → custom override for that standard category
        // Last write wins (handles accidental duplicate DB rows for the same name).
        val standardOverrides = mutableMapOf<String, DisplayCategory>()

        // Pure custom additions (no matching built-in) — LinkedHashMap preserves insertion order;
        // last write wins for the same name.
        val customAdditions = LinkedHashMap<String, DisplayCategory>()

        customList.forEach { custom ->
            if (custom.iconName.startsWith("hidden:") || custom.iconName == "hidden") return@forEach

            val standardMatch = ExpenseCategory.entries
                .firstOrNull { it.name.equals(custom.name, ignoreCase = true) }

            val entry = buildFromCustom(custom, canonicalEnumName = standardMatch?.name)

            if (standardMatch != null) {
                // Override an existing built-in — key is always the uppercase enum name
                standardOverrides[standardMatch.name.lowercase()] = entry
            } else {
                // Pure user-created category
                customAdditions[custom.name.lowercase()] = entry
            }
        }

        val result = mutableListOf<DisplayCategory>()

        // 1. Walk enum in declaration order; apply override in-place when present
        ExpenseCategory.entries.forEach { std ->
            val key = std.name.lowercase()
            if (hiddenKeys.contains(key)) return@forEach

            result.add(
                standardOverrides[key] ?: DisplayCategory(
                    name = std.name,
                    displayName = std.displayName,
                    icon = std.icon,
                    color = std.color,
                    type = std.type
                )
            )
        }

        // 2. Append brand-new custom categories that don't override any built-in
        customAdditions.values.forEach { entry ->
            if (!hiddenKeys.contains(entry.name.lowercase())) {
                result.add(entry)
            }
        }

        return result
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Convert a [CustomCategory] DB row into a [DisplayCategory].
     *
     * @param canonicalEnumName  If this row overrides a built-in, pass the exact
     *   [ExpenseCategory.name] so the returned [DisplayCategory.name] is the stable DB key.
     *   Pass null for brand-new user-created categories.
     */
    private fun buildFromCustom(
        custom: CustomCategory,
        canonicalEnumName: String? = null
    ): DisplayCategory {
        val parts = custom.iconName.split(":")
        val iconKey  = parts.getOrNull(0) ?: "category"
        val typeKey  = parts.getOrNull(1) ?: "EXPENSE"

        val icon  = getIconFromIconName(iconKey)
        val color = try {
            Color(android.graphics.Color.parseColor(custom.colorHex))
        } catch (_: Exception) {
            Color(0xFF6750A4)
        }

        // Use the standard's display name for overrides so the UI label is always consistent
        val standardMatch = if (canonicalEnumName != null)
            ExpenseCategory.entries.firstOrNull { it.name == canonicalEnumName }
        else
            ExpenseCategory.entries.firstOrNull { it.name.equals(custom.name, ignoreCase = true) }

        return DisplayCategory(
            name        = canonicalEnumName ?: custom.name,
            // Use stored custom.name as displayName unless the stored name is exactly
            // the canonical enum key (unchanged icon/color override). This lets
            // user-renamed categories (e.g. "DEBT" → "Debt") show their new name.
            displayName = if (canonicalEnumName != null && custom.name == canonicalEnumName)
                standardMatch?.displayName ?: custom.name
            else
                custom.name,
            icon        = icon,
            color       = color,
            isCustom    = true,
            customId    = custom.id,
            type        = typeKey
        )
    }
}


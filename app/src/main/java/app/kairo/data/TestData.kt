package app.kairo.data

import android.content.Context
import app.kairo.KairoApplication
import app.kairo.data.db.AccountEntity
import app.kairo.data.db.AccountType
import app.kairo.data.db.BudgetEntity
import app.kairo.data.db.CategoryEntity
import app.kairo.data.db.ListEntity
import app.kairo.data.db.RecurringEntity
import app.kairo.data.db.RecurringKind
import app.kairo.data.db.TaskEntity
import app.kairo.data.db.TransactionEntity
import app.kairo.data.db.TxKind
import app.kairo.data.model.ListColor
import app.kairo.data.model.ListShape
import app.kairo.data.model.Priority
import app.kairo.habits.HabitCheckEntity
import app.kairo.habits.HabitEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

/**
 * Debug builds only (owner, 2026-12-19): adds a full set of test data on top of whatever is there,
 * and takes exactly that back out again. The ids it adds are kept in prefs, so Remove never touches
 * your own data. Tasks go with their lists, transactions with their accounts, checks with habits;
 * events go in their own local calendar ([TestEvents]).
 */
object TestData {
    private const val PREFS = "testdata"

    fun present(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).contains("lists")

    suspend fun add(app: KairoApplication) {
        if (present(app)) return
        val db = app.database
        val today = LocalDate.now()
        val rnd = Random(19)

        // Tasks: a busy today (timeline), a few Anytime, overdue, upcoming and a month of done ones.
        val lists = listOf(
            ListEntity(name = "Side project", shape = ListShape.Gem, color = ListColor.Violet, position = 90),
            ListEntity(name = "Errands", shape = ListShape.Pentagon, color = ListColor.Coral, position = 91),
            ListEntity(name = "Reading", shape = ListShape.Triangle, color = ListColor.Teal, position = 92),
        ).map { db.lists().insert(it) }
        fun t(title: String, l: Int, due: LocalDate? = today, time: LocalTime? = null, p: Priority = Priority.None, done: Boolean = false, sub: Pair<Int, Int> = 0 to 0) =
            TaskEntity(title = title, listId = lists[l], due = due, time = time, priority = p, done = done, reminder = false,
                completedAt = if (done) System.currentTimeMillis() else null, subtasksDone = sub.first, subtasksTotal = sub.second)
        val zone = ZoneId.systemDefault()
        db.tasks().insertAll(listOf(
            t("Morning pages", 2, time = LocalTime.of(7, 30), done = true),
            t("Sketch onboarding screens", 0, time = LocalTime.of(9, 0), p = Priority.High, sub = 1 to 4),
            t("Pick up dry cleaning", 1, time = LocalTime.of(10, 30)),
            t("Lunch with Arjun", 1, time = LocalTime.of(13, 0)),
            t("Fix login crash", 0, time = LocalTime.of(14, 0), p = Priority.High),
            t("Review pull requests", 0, time = LocalTime.of(16, 30), p = Priority.Medium),
            t("Pharmacy run", 1, time = LocalTime.of(18, 45)),
            t("Read 30 pages", 2, time = LocalTime.of(21, 30), p = Priority.Low),
            t("Order printer ink", 1),
            t("Write release notes", 0, p = Priority.Medium, sub = 2 to 3),
            t("Return library book", 2, done = true),
            t("Update app icon", 0, today.minusDays(2), p = Priority.High),
            t("Renew bike insurance", 1, today.minusDays(1), p = Priority.Medium),
            t("Finish chapter 4 notes", 2, today.minusDays(3)),
            t("Plan sprint 12", 0, today.plusDays(1), LocalTime.of(10, 0), Priority.Medium),
            t("Buy birthday gift", 1, today.plusDays(2), p = Priority.High),
            t("Book club meetup", 2, today.plusDays(3), LocalTime.of(19, 0)),
            t("Ship beta to testers", 0, today.plusDays(4), p = Priority.High, sub = 0 to 5),
            t("Car service", 1, today.plusDays(6), LocalTime.of(9, 30)),
            t("Someday: learn Kotlin flows", 0, due = null),
        ) + (1..30).map { n ->
            val day = today.minusDays(rnd.nextLong(1, 40))
            TaskEntity(title = "Done task $n", listId = lists[rnd.nextInt(3)], due = day, done = true, reminder = false,
                completedAt = day.atTime(8 + rnd.nextInt(12), 0).atZone(zone).toInstant().toEpochMilli())
        })

        // Finance: three accounts and enough categories that the picker runs past the screen.
        val money = db.money()
        val accounts = listOf(
            AccountEntity(name = "Test bank", type = AccountType.Bank, color = ListColor.Indigo, openingPaise = 75_000_00, position = 90),
            AccountEntity(name = "Test card", type = AccountType.Card, color = ListColor.Pink, openingPaise = 0, position = 91),
            AccountEntity(name = "Test wallet", type = AccountType.Wallet, color = ListColor.Amber, openingPaise = 3_000_00, position = 92),
        ).map { money.insertAccount(it) }
        val catSpecs = listOf(
            "Coffee" to "local_cafe", "Takeout" to "fastfood", "Fuel" to "local_gas_station", "Rent" to "home",
            "Gym" to "fitness_center", "Movies" to "movie", "Parties" to "celebration", "Travel" to "flight",
            "Courses" to "school", "Pet care" to "pets", "Gifts" to "redeem", "Work gear" to "work",
            "Games" to "sports_esports", "Pharmacy" to "medical_services",
        )
        val shapes = listOf(ListShape.Hexagon, ListShape.Triangle, ListShape.Square, ListShape.Pentagon, ListShape.Gem)
        val cats = catSpecs.mapIndexed { i, (name, icon) ->
            money.insertCategory(CategoryEntity(name = name, icon = icon, color = ListColor.entries[i % ListColor.entries.size], shape = shapes[i % shapes.size]))
        }
        val freelance = money.insertCategory(CategoryEntity(name = "Freelance", icon = "payments", color = ListColor.Green, shape = ListShape.Square, income = true))
        val titles = listOf("Blue Tokai", "Swiggy", "Shell", "Landlord", "Cult.fit", "PVR", "Friday drinks", "Indigo", "Coursera", "Vet", "Gift", "Keyboard", "Steam", "Apollo")
        repeat(80) {
            val c = rnd.nextInt(cats.size)
            val day = today.minusDays(rnd.nextLong(0, 60))
            money.insertTx(TransactionEntity(
                accountId = accounts[rnd.nextInt(accounts.size)], kind = TxKind.Expense, amountPaise = (60 + rnd.nextInt(3_000)) * 100L,
                categoryId = cats[c], date = day, time = LocalTime.of(8 + rnd.nextInt(14), rnd.nextInt(60)), note = titles[c],
                tags = if (rnd.nextInt(5) == 0) "#test" else "",
            ))
        }
        listOf(0L, 30L).forEach { back ->
            money.insertTx(TransactionEntity(accountId = accounts[0], kind = TxKind.Income, amountPaise = 45_000_00, categoryId = freelance,
                date = today.minusDays(back), time = LocalTime.of(11, 0), note = "Client invoice"))
        }
        app.money.save(null, TxKind.Transfer, 5_000_00, accounts[0], accounts[2], null, today.minusDays(3), LocalTime.of(10, 0), "Top up wallet", "", "")
        money.insertBudget(BudgetEntity(categoryId = cats[1], limitPaise = 4_000_00))
        money.insertRecurring(RecurringEntity(name = "Gym membership", kind = RecurringKind.Subscription, amountPaise = 1_499_00,
            accountId = accounts[1], categoryId = cats[4], monthlyDay = today.plusDays(4).dayOfMonth, nextDue = today.plusDays(4)))
        money.insertRecurring(RecurringEntity(name = "Flat rent", kind = RecurringKind.Bill, amountPaise = 18_000_00,
            accountId = accounts[0], categoryId = cats[3], monthlyDay = today.plusDays(10).dayOfMonth, nextDue = today.plusDays(10)))

        // Habits: one of each kind, with five weeks of history (mostly kept, a few misses).
        val habits = db.habits()
        val hs = listOf(
            HabitEntity(name = "Stretch", shape = ListShape.Hexagon, color = ListColor.Green, icon = "fitness_center", position = 90, createdAt = today.minusDays(40)),
            HabitEntity(name = "Water", shape = ListShape.Square, color = ListColor.Teal, goal = "count", target = 8.0, unit = "glasses", position = 91, createdAt = today.minusDays(40)),
            HabitEntity(name = "Meditate", shape = ListShape.Gem, color = ListColor.Violet, goal = "time", target = 10.0, position = 92, createdAt = today.minusDays(40)),
            HabitEntity(name = "Run", shape = ListShape.Pentagon, color = ListColor.Coral, perWeek = 3, position = 93, createdAt = today.minusDays(40)),
            HabitEntity(name = "Guitar", shape = ListShape.Triangle, color = ListColor.Amber, days = "0,2,4", position = 94, createdAt = today.minusDays(40)),
        ).map { habits.insert(it) }
        for (back in 1L..35L) {
            val d = today.minusDays(back)
            if (rnd.nextInt(6) != 0) habits.put(HabitCheckEntity(hs[0], d))
            habits.put(HabitCheckEntity(hs[1], d, state = if (rnd.nextInt(4) == 0) 0 else 1, value = (4 + rnd.nextInt(5)).toDouble()))
            if (rnd.nextInt(4) != 0) habits.put(HabitCheckEntity(hs[2], d, value = (5 + rnd.nextInt(11)).toDouble()))
            if (rnd.nextInt(7) < 3) habits.put(HabitCheckEntity(hs[3], d))
            if (d.dayOfWeek.value - 1 in listOf(0, 2, 4) && rnd.nextInt(5) != 0) habits.put(HabitCheckEntity(hs[4], d))
        }
        habits.put(HabitCheckEntity(hs[1], today, state = 0, value = 3.0))

        val cal = if (app.phoneCalendar.canWrite()) TestEvents.add(app) else null
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .apply { if (cal != null) putLong("calendar", cal) }
            .putString("lists", lists.joinToString(",")).putString("accounts", accounts.joinToString(","))
            .putString("categories", (cats + freelance).joinToString(",")).putString("habits", hs.joinToString(",")).apply()
    }

    /** Removes only what [add] put in. */
    suspend fun remove(app: KairoApplication) {
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        fun ids(key: String) = prefs.getString(key, "").orEmpty().split(",").filter { it.isNotBlank() }.joinToString(",") { it.toLong().toString() }
        val lists = ids("lists"); val accounts = ids("accounts"); val cats = ids("categories"); val habits = ids("habits")
        if (prefs.contains("calendar")) TestEvents.remove(app, prefs.getLong("calendar", -1))
        val db = app.database
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            db.runInTransaction {
                val sql = db.openHelper.writableDatabase
                if (lists.isNotEmpty()) { sql.execSQL("DELETE FROM tasks WHERE listId IN ($lists)"); sql.execSQL("DELETE FROM lists WHERE id IN ($lists)") }
                if (accounts.isNotEmpty()) {
                    sql.execSQL("DELETE FROM transactions WHERE accountId IN ($accounts)")
                    sql.execSQL("DELETE FROM recurring WHERE accountId IN ($accounts)")
                    sql.execSQL("DELETE FROM budgets WHERE accountId IN ($accounts)")
                    sql.execSQL("DELETE FROM accounts WHERE id IN ($accounts)")
                }
                if (cats.isNotEmpty()) {
                    sql.execSQL("DELETE FROM budgets WHERE categoryId IN ($cats)")
                    sql.execSQL("UPDATE transactions SET categoryId = NULL WHERE categoryId IN ($cats)") // any of yours you filed under them
                    sql.execSQL("DELETE FROM categories WHERE id IN ($cats)")
                }
                if (habits.isNotEmpty()) {
                    sql.execSQL("DELETE FROM habit_checks WHERE habitId IN ($habits)")
                    sql.execSQL("DELETE FROM habit_notes WHERE habitId IN ($habits)")
                    sql.execSQL("DELETE FROM habits WHERE id IN ($habits)")
                }
            }
        }
        // Room doesn't see raw SQL on its own; this tells every open query to reload.
        db.invalidationTracker.refreshVersionsAsync()
        prefs.edit().clear().apply()
    }
}

package com.wealthwise.ui

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import com.wealthwise.R
import com.wealthwise.data.DBHelper
import com.wealthwise.utils.SessionManager
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {
    private var dbHelper: DBHelper? = null
    private var sessionManager: SessionManager? = null
    private var tvGreeting: TextView? = null
    private var tvBudgetStatus: TextView? = null
    private var tvCurrentTotal: TextView? = null
    private var tvPoints: TextView? = null
    private var tvStreak: TextView? = null
    private var barChart: BarChart? = null
    private var lineChart: LineChart? = null
    private var userId = 0

    @Override
    protected fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dbHelper = DBHelper(this)
        sessionManager = SessionManager(this)
        userId = sessionManager.getUserId()

        if (userId == -1) {
            logout()
            return
        }

        // Initialize views
        tvGreeting = findViewById(R.id.tvGreeting)
        tvBudgetStatus = findViewById(R.id.tvBudgetStatus)
        tvCurrentTotal = findViewById(R.id.tvCurrentTotal)
        tvPoints = findViewById(R.id.tvPoints)
        tvStreak = findViewById(R.id.tvStreak)
        barChart = findViewById(R.id.barChart)
        lineChart = findViewById(R.id.lineChart)

        // Button click listeners
        findViewById(R.id.btnAddExpense).setOnClickListener({ v ->
            startActivity(
                Intent(
                    this,
                    AddExpenseActivity::class.java
                )
            )
        })
        findViewById(R.id.btnViewExpenses).setOnClickListener({ v ->
            startActivity(
                Intent(
                    this,
                    ExpenseListActivity::class.java
                )
            )
        })
        findViewById(R.id.btnManageCategories).setOnClickListener({ v ->
            startActivity(
                Intent(
                    this,
                    ManageCategoriesActivity::class.java
                )
            )
        })
        findViewById(R.id.btnSetBudget).setOnClickListener({ v -> showSetBudgetDialog() })
        findViewById(R.id.btnViewGraphs).setOnClickListener({ v -> showGraphsDialog() })
        findViewById(R.id.btnViewBadges).setOnClickListener({ v -> showBadgesDialog() })
        findViewById(R.id.btnLogout).setOnClickListener({ v -> logout() })

        updateDashboard()
        setupBarChart()
        setupLineChart()
        checkAndAwardBadges()
    }

    @Override
    protected fun onResume() {
        super.onResume()
        updateDashboard()
        setupBarChart()
        setupLineChart()
    }

    private fun updateDashboard() {
        val yearMonth: String? = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
        val total: Double = dbHelper.getTotalExpensesForCurrentMonth(userId, yearMonth)
        tvCurrentTotal.setText(String.format("R$%.2f", total))

        val minGoal: Double = sessionManager.getMonthlyMinGoal(userId)
        val maxGoal: Double = sessionManager.getMonthlyMaxGoal(userId)

        val status: String?
        if (minGoal > 0 && maxGoal > 0) {
            if (total < minGoal) {
                status = "⚠️ Below minimum goal (R$" + String.format("%.2f", minGoal) + ")"
            } else if (total > maxGoal) {
                status = "⚠️ Exceeded max budget (R$" + String.format("%.2f", maxGoal) + ")"
            } else {
                status = "✅ Within budget (R$" + String.format(
                    "%.2f",
                    minGoal
                ) + " - R$" + String.format("%.2f", maxGoal) + ")"
            }
        } else {
            status = "Set budget goals (Min & Max)"
        }
        tvBudgetStatus.setText(status)

        tvGreeting.setText("Hello, " + sessionManager.getUserName())

        val points: Int = sessionManager.getUserPoints(userId)
        val streak: Int = sessionManager.getUserStreak(userId)
        tvPoints.setText("🏆 " + points)
        tvStreak.setText("🔥 " + streak + " day streak")
    }

    private fun setupBarChart() {
        val categories: Array<String?> = dbHelper.getAllCategoryNames(userId)
        val amounts = DoubleArray(categories.size)

        val yearMonth: String? = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
        for (i in categories.indices) {
            amounts[i] = dbHelper.getCategoryTotalForMonth(userId, categories[i], yearMonth)
        }

        val entries: ArrayList<BarEntry?> = ArrayList()
        for (i in amounts.indices) {
            entries.add(BarEntry(i, amounts[i].toFloat()))
        }

        val dataSet: BarDataSet = BarDataSet(entries, "Spending by Category")
        dataSet.setColors(this.categoryColors)
        dataSet.setValueTextSize(10f)

        val barData: BarData = BarData(dataSet)
        barChart.setData(barData)
        barChart.getDescription().setEnabled(false)
        barChart.animateY(1000)

        val xAxis: XAxis = barChart.getXAxis()
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM)
        xAxis.setValueFormatter(IndexAxisValueFormatter(categories))
        xAxis.setLabelCount(categories.size, true)
        xAxis.setTextSize(10f)

        barChart.invalidate()
    }

    private fun setupLineChart() {
        val entries: ArrayList<Entry?> = ArrayList()
        val dates: ArrayList<String?> = ArrayList()

        val minGoal: Double = sessionManager.getMonthlyMinGoal(userId)
        val maxGoal: Double = sessionManager.getMonthlyMaxGoal(userId)

        val cal: Calendar = Calendar.getInstance()
        for (i in 29 downTo 0) {
            cal.setTime(Date())
            cal.add(Calendar.DAY_OF_YEAR, -i)
            val dateStr: String? =
                SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(cal.getTime())
            val dailyTotal: Double = dbHelper.getDailyTotal(userId, dateStr)
            entries.add(Entry((29 - i), dailyTotal.toFloat()))
            dates.add(SimpleDateFormat("dd/MM", Locale.getDefault()).format(cal.getTime()))
        }

        val lineDataSet: LineDataSet = LineDataSet(entries, "Daily Spending")
        lineDataSet.setColor(ContextCompat.getColor(this, R.color.primary_color))
        lineDataSet.setCircleColor(ContextCompat.getColor(this, R.color.primary_color))
        lineDataSet.setLineWidth(2f)
        lineDataSet.setCircleRadius(4f)
        lineDataSet.setDrawValues(false)
        lineDataSet.setFillColor(ContextCompat.getColor(this, R.color.primary_color_light))
        lineDataSet.setDrawFilled(true)

        if (maxGoal > 0) {
            val maxEntries: ArrayList<Entry?> = ArrayList()
            for (i in 0..29) {
                maxEntries.add(Entry(i, maxGoal.toFloat()))
            }
            val maxDataSet: LineDataSet =
                LineDataSet(maxEntries, "Max Goal (R$" + String.format("%.0f", maxGoal) + ")")
            maxDataSet.setColor(Color.RED)
            maxDataSet.setLineWidth(1.5f)
            maxDataSet.setDrawCircles(false)
            maxDataSet.setDrawValues(false)
            maxDataSet.enableDashedLine(10f, 5f, 0f)

            if (minGoal > 0) {
                val minEntries: ArrayList<Entry?> = ArrayList()
                for (i in 0..29) {
                    minEntries.add(Entry(i, minGoal.toFloat()))
                }
                val minDataSet: LineDataSet =
                    LineDataSet(minEntries, "Min Goal (R$" + String.format("%.0f", minGoal) + ")")
                minDataSet.setColor(Color.YELLOW)
                minDataSet.setLineWidth(1.5f)
                minDataSet.setDrawCircles(false)
                minDataSet.setDrawValues(false)
                minDataSet.enableDashedLine(10f, 5f, 0f)

                val lineData: LineData = LineData(lineDataSet, maxDataSet, minDataSet)
                lineChart.setData(lineData)
            } else {
                val lineData: LineData = LineData(lineDataSet, maxDataSet)
                lineChart.setData(lineData)
            }
        } else {
            val lineData: LineData = LineData(lineDataSet)
            lineChart.setData(lineData)
        }

        lineChart.getDescription().setEnabled(false)
        lineChart.animateX(1000)

        val xAxis: XAxis = lineChart.getXAxis()
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM)
        xAxis.setLabelCount(6, true)
        xAxis.setValueFormatter(object : ValueFormatter() {
            @Override
            fun getFormattedValue(value: Float): String? {
                val index = value.toInt()
                if (index < dates.size()) return dates.get(index)
                return ""
            }
        })
        xAxis.setTextSize(8f)

        lineChart.invalidate()
    }

    private fun showGraphsDialog() {
        val view: View = getLayoutInflater().inflate(R.layout.dialog_graphs, null)
        val periodSpinner: Spinner = view.findViewById(R.id.periodSpinner)
        val categoryChart: BarChart = view.findViewById(R.id.categoryChart)

        val periods = arrayOf<String?>("This Month", "Last 3 Months", "This Year")
        val adapter: ArrayAdapter<String?> =
            ArrayAdapter(this, android.R.layout.simple_spinner_item, periods)
        periodSpinner.setAdapter(adapter)

        periodSpinner.setOnItemSelectedListener(object : OnItemSelectedListener() {
            @Override
            fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateCategoryChart(categoryChart, position)
            }

            @Override
            fun onNothingSelected(parent: AdapterView<*>?) {
            }
        })

        updateCategoryChart(categoryChart, 0)

        Builder(this)
            .setTitle("📊 Spending Analytics")
            .setView(view)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun updateCategoryChart(chart: BarChart, period: Int) {
        val categories: Array<String?> = dbHelper.getAllCategoryNames(userId)
        val amounts = DoubleArray(categories.size)

        val cal: Calendar = Calendar.getInstance()

        for (i in categories.indices) {
            var total = 0.0
            when (period) {
                0 -> {
                    val yearMonth: String? =
                        SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
                    total = dbHelper.getCategoryTotalForMonth(userId, categories[i], yearMonth)
                }

                1 -> {
                    val m = 0
                    while (m < 3) {
                        cal.setTime(Date())
                        cal.add(Calendar.MONTH, -m)
                        val ym: String? =
                            SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(cal.getTime())
                        total += dbHelper.getCategoryTotalForMonth(userId, categories[i], ym)
                        m++
                    }
                }

                2 -> {
                    val year: Int = Calendar.getInstance().get(Calendar.YEAR)
                    total = dbHelper.getCategoryTotalForYear(userId, categories[i], year)
                }
            }
            amounts[i] = total
        }

        val entries: ArrayList<BarEntry?> = ArrayList()
        for (i in amounts.indices) {
            entries.add(BarEntry(i, amounts[i].toFloat()))
        }

        val dataSet: BarDataSet = BarDataSet(entries, "Spending by Category")
        dataSet.setColors(this.categoryColors)

        val barData: BarData = BarData(dataSet)
        chart.setData(barData)
        chart.getDescription().setEnabled(false)
        chart.animateY(500)

        val minGoal: Double = sessionManager.getMonthlyMinGoal(userId)
        val maxGoal: Double = sessionManager.getMonthlyMaxGoal(userId)

        if (maxGoal > 0) {
            chart.getAxisLeft().removeAllLimitLines()
            val llMax: com.github.mikephil.charting.components.LimitLine =
                LimitLine(maxGoal.toFloat(), "Max Goal")
            llMax.setLineColor(Color.RED)
            llMax.setLineWidth(2f)
            llMax.enableDashedLine(10f, 5f, 0f)
            chart.getAxisLeft().addLimitLine(llMax)
        }

        if (minGoal > 0) {
            val llMin: com.github.mikephil.charting.components.LimitLine =
                LimitLine(minGoal.toFloat(), "Min Goal")
            llMin.setLineColor(Color.YELLOW)
            llMin.setLineWidth(2f)
            llMin.enableDashedLine(10f, 5f, 0f)
            chart.getAxisLeft().addLimitLine(llMin)
        }

        val xAxis: XAxis = chart.getXAxis()
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM)
        xAxis.setValueFormatter(IndexAxisValueFormatter(categories))

        chart.invalidate()
    }

    private fun showSetBudgetDialog() {
        val view: View = getLayoutInflater().inflate(R.layout.dialog_budget, null)
        val etMin: EditText = view.findViewById(R.id.etMinGoal)
        val etMax: EditText = view.findViewById(R.id.etMaxGoal)

        etMin.setText(String.valueOf(sessionManager.getMonthlyMinGoal(userId)))
        etMax.setText(String.valueOf(sessionManager.getMonthlyMaxGoal(userId)))

        Builder(this)
            .setTitle("Set Monthly Budget Goals")
            .setView(view)
            .setPositiveButton("Save", { dialog, which ->
                try {
                    val min: Double = Double.parseDouble(etMin.getText().toString())
                    val max: Double = Double.parseDouble(etMax.getText().toString())
                    if (min >= 0 && max >= min) {
                        sessionManager.setMonthlyMinGoal(userId, min)
                        sessionManager.setMonthlyMaxGoal(userId, max)
                        updateDashboard()
                        setupBarChart()
                        setupLineChart()
                        Toast.makeText(this, "Budget goals saved!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(
                            this,
                            "Min must be ≥ 0 and Max must be ≥ Min",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } catch (e: NumberFormatException) {
                    Toast.makeText(this, "Please enter valid numbers", Toast.LENGTH_SHORT).show()
                }
            })
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showBadgesDialog() {
        val badges = this.badges
        val points: Int = sessionManager.getUserPoints(userId)

        val view: View = getLayoutInflater().inflate(R.layout.dialog_badges, null)
        val tvTotalPoints: TextView = view.findViewById(R.id.tvTotalPoints)
        val badgesContainer: LinearLayout = view.findViewById(R.id.badgesContainer)

        tvTotalPoints.setText("Total Points: " + points)

        badgesContainer.removeAllViews()
        for (badge in badges) {
            val badgeView: View = getLayoutInflater().inflate(R.layout.item_badge, null)
            val tvBadgeIcon: TextView = badgeView.findViewById(R.id.tvBadgeIcon)
            val tvBadgeName: TextView = badgeView.findViewById(R.id.tvBadgeName)
            val tvBadgeDesc: TextView = badgeView.findViewById(R.id.tvBadgeDesc)

            tvBadgeIcon.setText(badge.icon)
            tvBadgeName.setText(badge.name)
            tvBadgeDesc.setText(badge.description)

            if (!badge.isUnlocked) {
                badgeView.setAlpha(0.5f)
            }

            badgesContainer.addView(badgeView)
        }

        Builder(this)
            .setTitle("🏆 Achievements & Badges")
            .setView(view)
            .setPositiveButton("Close", null)
            .show()
    }

    private val badges: List<Badge?>
        get() {
            val totalExpenses: Int = dbHelper.getTotalExpenseCount(userId)
            val monthlyTotal: Double = dbHelper.getCurrentMonthTotal(userId)
            val streak: Int = sessionManager.getUserStreak(userId)
            val minGoal: Double = sessionManager.getMonthlyMinGoal(userId)
            val maxGoal: Double = sessionManager.getMonthlyMaxGoal(userId)
            val categoriesUsed: Int = dbHelper.getDistinctCategoryCount(userId)

            val badges: List<Badge?> = ArrayList()
            badges.add(
                com.wealthwise.ui.MainActivity.Badge(
                    "🎯",
                    "First Expense",
                    "Added your first expense",
                    totalExpenses >= 1
                )
            )
            badges.add(
                com.wealthwise.ui.MainActivity.Badge(
                    "🔥",
                    "7-Day Streak",
                    "Logged expenses for 7 days straight",
                    streak >= 7
                )
            )
            badges.add(
                com.wealthwise.ui.MainActivity.Badge(
                    "👑", "Budget Master", "Stayed within budget for a month",
                    monthlyTotal >= minGoal && monthlyTotal <= maxGoal && minGoal > 0
                )
            )
            badges.add(
                com.wealthwise.ui.MainActivity.Badge(
                    "📊",
                    "Category King",
                    "Used all expense categories",
                    categoriesUsed >= 5
                )
            )
            badges.add(
                com.wealthwise.ui.MainActivity.Badge(
                    "⭐", "Saving Star", "Spent less than minimum goal",
                    monthlyTotal < minGoal && minGoal > 0 && monthlyTotal > 0
                )
            )
            badges.add(
                com.wealthwise.ui.MainActivity.Badge(
                    "📝",
                    "Expense Logger",
                    "Added 20 expenses",
                    totalExpenses >= 20
                )
            )
            badges.add(
                com.wealthwise.ui.MainActivity.Badge(
                    "🏆", "Budget Champion", "Perfect budget month",
                    monthlyTotal >= minGoal && monthlyTotal <= maxGoal && monthlyTotal > 0 && minGoal > 0
                )
            )
            badges.add(
                com.wealthwise.ui.MainActivity.Badge(
                    "💪",
                    "Consistent Logger",
                    "Logged expenses for 30 days",
                    streak >= 30
                )
            )

            return badges
        }

    private fun checkAndAwardBadges() {
        val totalExpenses: Int = dbHelper.getTotalExpenseCount(userId)
        val streak: Int = sessionManager.getUserStreak(userId)
        val points: Int = sessionManager.getUserPoints(userId)
        var newPoints = points
        val message: StringBuilder = StringBuilder()

        if (totalExpenses == 1 && !sessionManager.getBadgeUnlocked(userId, "first_expense")) {
            newPoints += 10
            message.append("🎯 Unlocked: First Expense! +10 pts\n")
            sessionManager.setBadgeUnlocked(userId, "first_expense", true)
        }
        if (streak >= 7 && !sessionManager.getBadgeUnlocked(userId, "streak_7")) {
            newPoints += 50
            message.append("🔥 Unlocked: 7-Day Streak! +50 pts\n")
            sessionManager.setBadgeUnlocked(userId, "streak_7", true)
        }
        if (totalExpenses >= 20 && !sessionManager.getBadgeUnlocked(userId, "expense_logger")) {
            newPoints += 25
            message.append("📝 Unlocked: Expense Logger! +25 pts\n")
            sessionManager.setBadgeUnlocked(userId, "expense_logger", true)
        }
        if (streak >= 30 && !sessionManager.getBadgeUnlocked(userId, "consistent_logger")) {
            newPoints += 100
            message.append("💪 Unlocked: Consistent Logger! +100 pts\n")
            sessionManager.setBadgeUnlocked(userId, "consistent_logger", true)
        }

        if (message.length() > 0) {
            sessionManager.setUserPoints(userId, newPoints)
            Toast.makeText(this, message.toString(), Toast.LENGTH_LONG).show()
            updateDashboard()
        }
    }

    private val categoryColors: IntArray
        get() = intArrayOf(
            ContextCompat.getColor(this, R.color.category_food),
            ContextCompat.getColor(this, R.color.category_transport),
            ContextCompat.getColor(this, R.color.category_entertainment),
            ContextCompat.getColor(this, R.color.category_utilities),
            ContextCompat.getColor(this, R.color.category_shopping)
        )

    private fun logout() {
        sessionManager.clearSession()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    internal class Badge(
        var icon: String?,
        var name: String?,
        var description: String?,
        var isUnlocked: Boolean
    )
}
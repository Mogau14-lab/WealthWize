package com.wealthwise.ui

import android.app.DatePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.DatePicker
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.wealthwise.R
import com.wealthwise.data.DBHelper
import java.util.*

class CategoryReportActivity : AppCompatActivity() {

    private lateinit var dbHelper: DBHelper
    private lateinit var recyclerView: RecyclerView
    private lateinit var btnFilter: Button
    private lateinit var tvStartDate: TextView
    private lateinit var tvEndDate: TextView
    private var startDate: String? = null
    private var endDate: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_category_report)
        Log.d("WealthWise", "📊 category report")

        dbHelper = DBHelper(this)
        recyclerView = findViewById(R.id.rvCategoryTotals)
        btnFilter = findViewById(R.id.btnFilterReport)
        tvStartDate = findViewById(R.id.tvReportStart)
        tvEndDate = findViewById(R.id.tvReportEnd)
        recyclerView.layoutManager = LinearLayoutManager(this)

        tvStartDate.setOnClickListener { showDatePicker(true) }
        tvEndDate.setOnClickListener { showDatePicker(false) }
        btnFilter.setOnClickListener { loadReport() }
        loadReport()
    }

    private fun showDatePicker(isStart: Boolean) {
        val cal = Calendar.getInstance()
        DatePickerDialog(this, { _: DatePicker, y: Int, m: Int, d: Int ->
            val date = String.format("%04d-%02d-%02d", y, m + 1, d)
            if (isStart) { startDate = date; tvStartDate.text = date } else { endDate = date; tvEndDate.text = date }
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun loadReport() {
        val cursor = if (startDate != null && endDate != null)
            dbHelper.getCategoryTotals(startDate, endDate) else dbHelper.getCategoryTotals()
        val totals = mutableListOf<CategoryTotal>()
        while (cursor.moveToNext()) totals.add(CategoryTotal(cursor.getString(0), cursor.getDouble(1)))
        cursor.close()
        recyclerView.adapter = CategoryTotalsAdapter(totals)
    }

    data class CategoryTotal(val category: String, val total: Double)

    inner class CategoryTotalsAdapter(private val list: List<CategoryTotal>) :
        RecyclerView.Adapter<CategoryTotalsAdapter.ViewHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(layoutInflater.inflate(android.R.layout.simple_list_item_2, parent, false))
        override fun onBindViewHolder(holder: ViewHolder, pos: Int) {
            holder.text1.text = list[pos].category
            holder.text2.text = "R${list[pos].total}"
        }
        override fun getItemCount() = list.size
        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val text1: TextView = view.findViewById(android.R.id.text1)
            val text2: TextView = view.findViewById(android.R.id.text2)
        }
    }
}
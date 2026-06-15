package com.wealthwise.ui

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.wealthwise.R
import com.wealthwise.data.DBHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class AddExpenseActivity : AppCompatActivity() {

    private lateinit var dbHelper: DBHelper
    private lateinit var etTitle: EditText
    private lateinit var etAmount: EditText
    private lateinit var tvDate: TextView
    private lateinit var btnPickDate: Button
    private lateinit var spinnerCategory: Spinner
    private lateinit var btnCapturePhoto: Button
    private lateinit var btnPickFromGallery: Button
    private lateinit var ivPreview: ImageView
    private lateinit var btnSave: Button

    private var selectedDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    private var imagePath: String? = null
    private var currentPhotoPath: String? = null
    private var categoryList: List<Pair<Int, String>> = emptyList()
    private var selectedCategoryId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_expense)

        Log.d("WealthWise", "➕ add expense screen")

        dbHelper = DBHelper(this)

        etTitle = findViewById(R.id.etTitle)
        etAmount = findViewById(R.id.etAmount)
        tvDate = findViewById(R.id.tvDate)
        btnPickDate = findViewById(R.id.btnPickDate)
        spinnerCategory = findViewById(R.id.spinnerCategory)
        btnCapturePhoto = findViewById(R.id.btnCapturePhoto)
        btnPickFromGallery = findViewById(R.id.btnPickFromGallery)
        ivPreview = findViewById(R.id.ivPreview)
        btnSave = findViewById(R.id.btnSaveExpense)

        loadCategories()
        tvDate.text = selectedDate
        btnPickDate.setOnClickListener { showDatePicker() }
        btnCapturePhoto.setOnClickListener { dispatchTakePictureIntent() }
        btnPickFromGallery.setOnClickListener { openGallery() }
        btnSave.setOnClickListener { saveExpense() }
    }

    private fun loadCategories() {
        categoryList = dbHelper.getAllCategories()
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, categoryList.map { it.second })
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerCategory.adapter = adapter
        if (categoryList.isNotEmpty()) selectedCategoryId = categoryList[0].first
        spinnerCategory.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: android.view.View?, pos: Int, id: Long) {
                selectedCategoryId = categoryList[pos].first
            }
            override fun onNothingSelected(parent: AdapterView<*>) {}
        }
    }

    private fun showDatePicker() {
        val cal = Calendar.getInstance()
        DatePickerDialog(this, { _: DatePicker, y: Int, m: Int, d: Int ->
            selectedDate = String.format("%04d-%02d-%02d", y, m + 1, d)
            tvDate.text = selectedDate
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun dispatchTakePictureIntent() {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        if (intent.resolveActivity(packageManager) != null) {
            val photoFile = createImageFile()
            currentPhotoPath = photoFile.absolutePath
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", photoFile)
            intent.putExtra(MediaStore.EXTRA_OUTPUT, uri)
            startActivityForResult(intent, REQUEST_IMAGE_CAPTURE)
        } else Toast.makeText(this, "No camera", Toast.LENGTH_SHORT).show()
    }

    private fun openGallery() {
        startActivityForResult(Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI), REQUEST_PICK_IMAGE)
    }

    private fun createImageFile(): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val dir = getExternalFilesDir(null)
        return File.createTempFile("JPEG_${stamp}_", ".jpg", dir).apply { currentPhotoPath = absolutePath }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQUEST_IMAGE_CAPTURE -> if (resultCode == RESULT_OK) {
                imagePath = currentPhotoPath
                ivPreview.setImageURI(Uri.fromFile(File(imagePath)))
                ivPreview.visibility = ImageView.VISIBLE
            }
            REQUEST_PICK_IMAGE -> if (resultCode == RESULT_OK && data != null) {
                data.data?.let {
                    imagePath = getRealPathFromURI(it)
                    ivPreview.setImageURI(it)
                    ivPreview.visibility = ImageView.VISIBLE
                }
            }
        }
    }

    private fun getRealPathFromURI(uri: Uri): String? {
        val proj = arrayOf(MediaStore.Images.Media.DATA)
        contentResolver.query(uri, proj, null, null, null)?.use {
            if (it.moveToFirst()) return it.getString(it.getColumnIndexOrThrow(MediaStore.Images.Media.DATA))
        }
        return null
    }

    private fun saveExpense() {
        val title = etTitle.text.toString().trim()
        val amount = etAmount.text.toString().trim().toDoubleOrNull()
        if (title.isEmpty() || amount == null || amount <= 0) {
            Toast.makeText(this, "Invalid input", Toast.LENGTH_SHORT).show()
            return
        }
        if (dbHelper.addExpense(title, amount, selectedDate, selectedCategoryId, imagePath)) {
            Toast.makeText(this, "Expense added", Toast.LENGTH_SHORT).show()
            finish()
        } else Toast.makeText(this, "Failed", Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val REQUEST_IMAGE_CAPTURE = 1
        private const val REQUEST_PICK_IMAGE = 2
    }
}
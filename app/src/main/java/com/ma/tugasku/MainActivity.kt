package com.ma.tugasku

import android.Manifest
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.messaging.FirebaseMessaging
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var adapter: TaskAdapter
    private val taskList = mutableListOf<Task>()
    private var tasksListener: ListenerRegistration? = null

    private lateinit var rvTasks: RecyclerView
    private lateinit var tvEmptyState: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvUserEmail: TextView
    private lateinit var btnLogout: ImageButton
    private lateinit var fabAddTask: FloatingActionButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        auth = FirebaseAuth.getInstance()
        val currentUser = auth.currentUser
        if (currentUser == null) {
            navigateToLogin()
            return
        }

        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        db = FirebaseFirestore.getInstance()

        tvUserEmail = findViewById(R.id.tvUserEmail)
        btnLogout = findViewById(R.id.btnLogout)
        rvTasks = findViewById(R.id.rvTasks)
        tvEmptyState = findViewById(R.id.tvEmptyState)
        progressBar = findViewById(R.id.progressBar)
        fabAddTask = findViewById(R.id.fabAddTask)

        tvUserEmail.text = currentUser.email

        btnLogout.setOnClickListener {
            auth.signOut()
            Toast.makeText(this, "Berhasil Logout", Toast.LENGTH_SHORT).show()
            navigateToLogin()
        }

        setupRecyclerView()
        listenToTasks(currentUser.uid)

        fabAddTask.setOnClickListener { showTaskDialog(null) }

        requestNotificationPermission()
        fetchFCMToken()
    }

    override fun onDestroy() {
        super.onDestroy()
        tasksListener?.remove()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }
    }

    private fun fetchFCMToken() {
        Log.i("FCMToken", "Mulai mengambil token FCM...")
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val token = task.result
                Log.i("FCMToken", "=== FCM TOKEN SUCCESS ===")
                Log.i("FCMToken", token ?: "Token null")
                Log.i("FCMToken", "=========================")
            } else {
                Log.e("FCMToken", "=== FCM TOKEN FAILED ===", task.exception)
            }
        }
    }

    private fun setupRecyclerView() {
        adapter = TaskAdapter(
            tasks = taskList,
            onEditClick = { task -> showTaskDialog(task) },
            onDeleteClick = { task -> confirmDeleteTask(task) },
            onCheckedChange = { task, isChecked -> setTaskDone(task, isChecked) }
        )
        rvTasks.layoutManager = LinearLayoutManager(this)
        rvTasks.adapter = adapter
    }

    /**
     * Membaca collection "tasks" milik pengguna dengan addSnapshotListener,
     * jadi daftar langsung berubah setiap kali data di Firestore berubah.
     */
    private fun listenToTasks(userId: String) {
        progressBar.visibility = View.VISIBLE
        tasksListener = db.collection("tasks")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->
                progressBar.visibility = View.GONE
                if (error != null) {
                    Toast.makeText(
                        this,
                        "Error memuat data: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    taskList.clear()
                    for (doc in snapshot.documents) {
                        val task = doc.toObject(Task::class.java)
                        if (task != null) {
                            task.id = doc.id
                            taskList.add(task)
                        }
                    }
                    // Tugas yang belum selesai lebih dulu, lalu deadline terdekat.
                    taskList.sortWith(compareBy<Task> { it.isDone }.thenBy { it.deadline })
                    adapter.updateData(taskList)

                    if (taskList.isEmpty()) {
                        tvEmptyState.visibility = View.VISIBLE
                        rvTasks.visibility = View.GONE
                    } else {
                        tvEmptyState.visibility = View.GONE
                        rvTasks.visibility = View.VISIBLE
                    }
                }
            }
    }

    private fun showTaskDialog(taskToEdit: Task?) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_task, null)
        val tvDialogTitle = dialogView.findViewById<TextView>(R.id.tvDialogTitle)
        val etTitle = dialogView.findViewById<TextInputEditText>(R.id.etTitle)
        val etCourse = dialogView.findViewById<TextInputEditText>(R.id.etCourse)
        val etDeadline = dialogView.findViewById<TextInputEditText>(R.id.etDeadline)

        val isEditMode = taskToEdit != null
        val calendar = Calendar.getInstance()

        if (isEditMode && taskToEdit != null) {
            tvDialogTitle.text = "Edit Tugas"
            etTitle.setText(taskToEdit.title)
            etCourse.setText(taskToEdit.course)
            calendar.timeInMillis = taskToEdit.deadline
        } else {
            tvDialogTitle.text = "Tambah Tugas Baru"
        }

        etDeadline.setText(formatDate(calendar.timeInMillis))

        etDeadline.setOnClickListener {
            DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    calendar.set(year, month, dayOfMonth, 0, 0, 0)
                    calendar.set(Calendar.MILLISECOND, 0)
                    etDeadline.setText(formatDate(calendar.timeInMillis))
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setPositiveButton(if (isEditMode) "Simpan" else "Tambah", null)
            .setNegativeButton("Batal", null)
            .create()

        dialog.setOnShowListener {
            val positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            positiveBtn.setOnClickListener {
                val title = etTitle.text.toString().trim()
                val course = etCourse.text.toString().trim()

                if (title.isEmpty()) {
                    etTitle.error = "Judul tugas tidak boleh kosong"
                    return@setOnClickListener
                }

                val currentUserId = auth.currentUser?.uid ?: return@setOnClickListener

                if (isEditMode && taskToEdit != null) {
                    // Update
                    val updatedData = mapOf(
                        "title" to title,
                        "course" to course,
                        "deadline" to calendar.timeInMillis
                    )
                    db.collection("tasks").document(taskToEdit.id)
                        .update(updatedData)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Tugas berhasil diperbarui!", Toast.LENGTH_SHORT).show()
                            dialog.dismiss()
                        }
                        .addOnFailureListener { e ->
                            Toast.makeText(this, "Gagal memperbarui: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    // Create
                    val newTask = Task(
                        userId = currentUserId,
                        title = title,
                        course = course,
                        deadline = calendar.timeInMillis,
                        isDone = false,
                        createdAt = System.currentTimeMillis()
                    )
                    db.collection("tasks")
                        .add(newTask)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Tugas berhasil ditambahkan!", Toast.LENGTH_SHORT).show()
                            dialog.dismiss()
                        }
                        .addOnFailureListener { e ->
                            Toast.makeText(this, "Gagal menambahkan: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                }
            }
        }

        dialog.show()
    }

    private fun setTaskDone(task: Task, isDone: Boolean) {
        db.collection("tasks").document(task.id)
            .update("isDone", isDone)
            .addOnFailureListener { e ->
                Toast.makeText(this, "Gagal mengubah status: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun confirmDeleteTask(task: Task) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Tugas")
            .setMessage("Apakah Anda yakin ingin menghapus tugas '${task.title}'?")
            .setPositiveButton("Hapus") { _, _ ->
                db.collection("tasks").document(task.id)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Tugas dihapus!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Gagal menghapus: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun formatDate(millis: Long): String {
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return dateFormat.format(Date(millis))
    }

    private fun navigateToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}

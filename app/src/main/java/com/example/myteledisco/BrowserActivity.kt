package com.example.myteledisco

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class BrowserActivity : AppCompatActivity() {
    private val fileNames = mutableListOf<String>()
    private val filePaths = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.browser_activity)

        val listView = findViewById<ListView>(R.id.file_list)
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, fileNames)
        listView.adapter = adapter

        listView.onItemClickListener = AdapterView.OnItemClickListener { _, _, position, _ ->
            val path = filePaths[position]
            val intent = Intent(this, DownloadActivity::class.java)
            intent.putExtra("path", path)
            startActivity(intent)
        }

        listView.setOnItemLongClickListener { _, _, position, _ ->
            val path = filePaths[position]
            TgClient.getInstance(this).downloadFile(path, this) { success, error ->
                runOnUiThread {
                    if (success) Toast.makeText(this, "Saved to Downloads", Toast.LENGTH_SHORT).show()
                    else Toast.makeText(this, "Download failed: $error", Toast.LENGTH_LONG).show()
                }
            }
            true
        }

        TgClient.getInstance(this).listFiles("/") { files, error ->
            runOnUiThread {
                if (files != null) {
                    fileNames.clear()
                    filePaths.clear()
                    for (f in files) {
                        fileNames.add(f.name)
                        filePaths.add(f.path)
                    }
                    adapter.notifyDataSetChanged()
                } else {
                    Toast.makeText(this, "List error: $error", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
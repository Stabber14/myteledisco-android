package com.example.myteledisco

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class CodeActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.code_activity)

        val codeInput = findViewById<EditText>(R.id.code_input)
        val submitButton = findViewById<Button>(R.id.submit_code_button)
        val phone = intent.getStringExtra("phone") ?: ""

        submitButton.setOnClickListener {
            val code = codeInput.text.toString()
            if (code.isNotEmpty()) {
                TgClient.getInstance(this).checkCode(code) { success, error ->
                    runOnUiThread {
                        if (success) {
                            startActivity(Intent(this, BrowserActivity::class.java))
                            finishAffinity()
                        } else {
                            Toast.makeText(this, "Code error: $error", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            } else {
                Toast.makeText(this, "Enter code", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
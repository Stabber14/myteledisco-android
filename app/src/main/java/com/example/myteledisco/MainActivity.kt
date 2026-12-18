package com.example.myteledisco

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val phoneInput = findViewById<EditText>(R.id.phone_input)
        val sendButton = findViewById<Button>(R.id.send_code_button)

        sendButton.setOnClickListener {
            val phone = phoneInput.text.toString()
            if (phone.isNotEmpty()) {
                TgClient.getInstance(this).startAuth(phone) { success, error ->
                    runOnUiThread {
                        if (success) {
                            Toast.makeText(this, "Code sent", Toast.LENGTH_SHORT).show()
                            startActivity(Intent(this, CodeActivity::class.java).apply {
                                putExtra("phone", phone)
                            })
                        } else {
                            Toast.makeText(this, "Error: $error", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            } else {
                Toast.makeText(this, "Enter phone number", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
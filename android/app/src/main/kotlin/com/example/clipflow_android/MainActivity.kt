package com.example.clipflow_android

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // シンプルなUIをプログラムで作成
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        val playButton = Button(this).apply {
            text = "動画を再生"
            textSize = 18f
            setOnClickListener {
                // PlayerActivityを起動
                val intent = Intent(this@MainActivity, PlayerActivity::class.java)
                startActivity(intent)
            }
        }

        layout.addView(playButton)
        setContentView(layout)
    }
}

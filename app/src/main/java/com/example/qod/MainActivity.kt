package com.example.qod

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var tvQuote: TextView
    private lateinit var tvAuthor: TextView
    private lateinit var btnFetch: Button
    private lateinit var btnShare: Button
    private lateinit var progressBar: ProgressBar

    // Changed to ImageButton to support your new icon layout
    private lateinit var btnListen: ImageButton
    private lateinit var tts: TextToSpeech

    private lateinit var btnSave: com.airbnb.lottie.LottieAnimationView
    private lateinit var btnLibrary: Button

    // Registers the runtime permission dialog listener
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            fetchQuoteAndNotify()
        } else {
            Toast.makeText(this, "Notification permission denied", Toast.LENGTH_SHORT).show()
            // Still fetch the quote even if notification permission is rejected
            fetchQuoteDataOnly()
        }
    }

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvQuote = findViewById(R.id.tvQuote)
        tvAuthor = findViewById(R.id.tvAuthor)
        btnFetch = findViewById(R.id.btnFetch)
        btnShare = findViewById(R.id.btnShare)
        progressBar = findViewById(R.id.progressBar)
        btnListen = findViewById(R.id.btnListen)
        btnSave = findViewById(R.id.btnSave)
        btnLibrary = findViewById(R.id.btnLibrary)

        // Initialize the Android Text-to-Speech engine
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // Change language to Urdu (Pakistan)
                val result = tts.setLanguage(Locale("ur", "PK"))

                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Toast.makeText(this, "Urdu voice pack missing. Please install it in phone settings.", Toast.LENGTH_LONG).show()
                }
            }
        }

        createNotificationChannel()

        // --- FETCH BUTTON ---
        btnFetch.setOnClickListener {
            checkPermissionsAndExecute()
        }

        // --- SHARE BUTTON ---
        btnShare.setOnClickListener {
            val currentQuote = tvQuote.text.toString()
            val currentAuthor = tvAuthor.text.toString()

            // Prevent the user from sharing the default placeholder text
            if (currentQuote != "Click the button below to load an inspiring quote.") {
                // This is the Implicit Intent that opens the Android Share menu
                val shareIntent = android.content.Intent().apply {
                    action = android.content.Intent.ACTION_SEND
                    putExtra(android.content.Intent.EXTRA_TEXT, "$currentQuote\n$currentAuthor\n\n- Shared from QOD App")
                    type = "text/plain"
                }
                startActivity(android.content.Intent.createChooser(shareIntent, "Share quote via..."))
            } else {
                Toast.makeText(this, "Please generate a quote first!", Toast.LENGTH_SHORT).show()
            }
        }

        // --- LISTEN BUTTON ---
        btnListen.setOnClickListener {
            val currentQuote = tvQuote.text.toString()

            if (currentQuote != "Click the button below to load an inspiring quote.") {

                // Show a toast so the user knows it is translating
                Toast.makeText(this, "Translating to Urdu...", Toast.LENGTH_SHORT).show()

                // Create a new Retrofit instance for the Translation API
                val retrofit = Retrofit.Builder()
                    .baseUrl("https://api.mymemory.translated.net/")
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()

                val service = retrofit.create(TranslationApiService::class.java)

                // Fetch the translation
                service.translateText(currentQuote).enqueue(object : Callback<TranslationResponse> {
                    override fun onResponse(call: Call<TranslationResponse>, response: Response<TranslationResponse>) {
                        val translatedText = response.body()?.responseData?.translatedText

                        if (translatedText != null) {
                            // Speak the translated Urdu text!
                            tts.speak(translatedText, TextToSpeech.QUEUE_FLUSH, null, null)
                        }
                    }

                    override fun onFailure(call: Call<TranslationResponse>, t: Throwable) {
                        Toast.makeText(this@MainActivity, "Translation failed. Check internet.", Toast.LENGTH_SHORT).show()
                    }
                })

            } else {
                Toast.makeText(this, "Please generate a quote first!", Toast.LENGTH_SHORT).show()
            }
        } // <-- LISTEN BUTTON CORRECTLY CLOSED HERE

        // --- SAVE BUTTON LOGIC ---
        btnSave.setOnClickListener {
            val currentQuote = tvQuote.text.toString()
            val currentAuthor = tvAuthor.text.toString()

            if (currentQuote != "Click the button below to load an inspiring quote.") {

                // Play the Lottie Animation
                btnSave.playAnimation()

                // Save to SharedPreferences
                val sharedPreferences = getSharedPreferences("QOD_Prefs", Context.MODE_PRIVATE)
                val editor = sharedPreferences.edit()
                val gson = Gson()

                val savedJson = sharedPreferences.getString("FAV_QUOTES", "[]")
                val type = object : TypeToken<MutableList<Quote>>() {}.type
                val quoteList: MutableList<Quote> = gson.fromJson(savedJson, type)

                val newQuote = Quote(currentQuote, currentAuthor.replace("- ", ""))
                quoteList.add(newQuote)

                val newJson = gson.toJson(quoteList)
                editor.putString("FAV_QUOTES", newJson)
                editor.apply()

                Toast.makeText(this, "Saved to Library! ❤️", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Generate a quote first!", Toast.LENGTH_SHORT).show()
            }
        }

        // --- LIBRARY NAVIGATION LOGIC ---
        btnLibrary.setOnClickListener {
            val intent = android.content.Intent(this, FavoritesActivity::class.java)
            startActivity(intent)
        }

    }

    override fun onDestroy() {
        // Shut down TTS when the app is closed to save battery and memory
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
        super.onDestroy()
    }

    private fun checkPermissionsAndExecute() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                fetchQuoteAndNotify()
            } else {
                // This triggers the native Android system permission popup window
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            // Older Android versions don't need runtime notification permissions
            fetchQuoteAndNotify()
        }
    }

    private fun fetchQuoteAndNotify() {
        // 1. SHOW THE SPINNER AND CLEAR OLD TEXT
        progressBar.visibility = View.VISIBLE
        tvQuote.text = ""
        tvAuthor.text = ""
        btnFetch.isEnabled = false

        val retrofit = Retrofit.Builder()
            .baseUrl("https://zenquotes.io/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        val service = retrofit.create(QuoteApiService::class.java)
        service.getRandomQuote().enqueue(object : Callback<List<Quote>> {
            override fun onResponse(call: Call<List<Quote>>, response: Response<List<Quote>>) {
                // 2. HIDE THE SPINNER WHEN DATA ARRIVES
                progressBar.visibility = View.GONE
                btnFetch.isEnabled = true

                val quoteList = response.body()
                if (!quoteList.isNullOrEmpty()) {
                    val currentQuote = quoteList[0]
                    tvQuote.text = currentQuote.q
                    tvAuthor.text = "- ${currentQuote.a}"

                    // Fire local notification
                    sendNotification(currentQuote.q, currentQuote.a)
                }
            }

            override fun onFailure(call: Call<List<Quote>>, t: Throwable) {
                // 3. HIDE THE SPINNER IF IT FAILS
                progressBar.visibility = View.GONE
                btnFetch.isEnabled = true
                Toast.makeText(this@MainActivity, "Failed to connect to API", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun fetchQuoteDataOnly() {
        // Fallback option if user rejects permission panel
        progressBar.visibility = View.VISIBLE
        tvQuote.text = ""
        tvAuthor.text = ""
        btnFetch.isEnabled = false

        val retrofit = Retrofit.Builder()
            .baseUrl("https://zenquotes.io/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        val service = retrofit.create(QuoteApiService::class.java)
        service.getRandomQuote().enqueue(object : Callback<List<Quote>> {
            @SuppressLint("SetTextI18n")
            override fun onResponse(call: Call<List<Quote>>, response: Response<List<Quote>>) {
                progressBar.visibility = View.GONE
                btnFetch.isEnabled = true

                val quoteList = response.body()
                if (!quoteList.isNullOrEmpty()) {
                    tvQuote.text = quoteList[0].q
                    tvAuthor.text = "- ${quoteList[0].a}"
                }
            }
            override fun onFailure(call: Call<List<Quote>>, t: Throwable) {
                progressBar.visibility = View.GONE
                btnFetch.isEnabled = true
                Toast.makeText(this@MainActivity, "Failed to connect to API", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun sendNotification(quote: String, author: String) {
        val builder = NotificationCompat.Builder(this, "quote_channel")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("New Quote Available!")
            .setContentText("\"$quote\" - $author")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(1, builder.build())
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Quote Channel"
            val descriptionText = "Channel for Daily Quote Notifications"
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel("quote_channel", name, importance).apply {
                description = descriptionText
            }
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
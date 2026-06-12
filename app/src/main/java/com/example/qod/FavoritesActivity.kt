package com.example.qod

import android.annotation.SuppressLint
import android.content.Context
import com.example.qod.R
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ListView
import androidx.appcompat.app.AppCompatActivity
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class FavoritesActivity : AppCompatActivity() {

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_favorites)

        val listView = findViewById<ListView>(R.id.listViewFavorites)

        // Fetch the saved data from SharedPreferences
        val sharedPreferences = getSharedPreferences("QOD_Prefs", Context.MODE_PRIVATE)
        val savedJson = sharedPreferences.getString("FAV_QUOTES", "[]")

        // Convert it back into a list
        val gson = Gson()
        val type = object : TypeToken<MutableList<Quote>>() {}.type
        val quoteList: MutableList<Quote> = gson.fromJson(savedJson, type)

        // Format for the screen
        val displayList = ArrayList<String>()
        for (quote in quoteList) {
            displayList.add("\"${quote.q}\"\n${quote.a}")
        }

        // Attach to ListView
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, displayList)
        listView.adapter = adapter
    }
}
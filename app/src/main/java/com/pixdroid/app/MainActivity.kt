package com.pixdroid.app
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val prefs = getSharedPreferences("preferences", MODE_PRIVATE)
  setContent {
   var theme by remember { mutableStateOf(prefs.getString("theme","System") ?: "System") }
   var quality by remember { mutableStateOf(prefs.getString("quality","4K") ?: "4K") }
   var pairing by remember { mutableStateOf(prefs.getBoolean("pairing",true)) }
   val dark = theme == "Dark" || (theme == "System" && isSystemInDarkTheme())
   MaterialTheme(colorScheme = if(dark) darkColorScheme(primary=Color(0xFFC5B5FF)) else lightColorScheme(primary=Color(0xFF6550A0))) {
    var page by remember { mutableStateOf("Home") }
    var mode by remember { mutableStateOf("Batch") }
    var prompt by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptyList<android.net.Uri>()) }
    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { selected = listOfNotNull(it) }
    val multiple = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(100)) { selected = it }
    Scaffold(bottomBar={ NavigationBar { listOf("Home","Create","Results","Settings").forEach { tab -> NavigationBarItem(selected=page==tab,onClick={page=tab},icon={Text(tab.take(1))},label={Text(tab)}) } } }) { padding ->
     Column(Modifier.padding(padding).padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
      Text(if(page=="Home") "pixdroid." else page,style=MaterialTheme.typography.headlineLarge)
      when(page) {
       "Home" -> { Text("Reimagine everything.",style=MaterialTheme.typography.headlineMedium); listOf("Single","Batch","Reference").forEach { item -> FilledTonalButton(onClick={mode=item;selected=emptyList();page="Create"},modifier=Modifier.fillMaxWidth()){Text(item)} } }
       "Create" -> {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ listOf("Single","Batch","Reference").forEach { item -> FilterChip(selected=mode==item,onClick={mode=item;selected=emptyList()},label={Text(item)}) } }
        OutlinedButton(onClick={ val request=PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly); if(mode=="Batch") multiple.launch(request) else single.launch(request) }){Text("Select source images")}
        Text("${selected.size} selected")
        OutlinedTextField(value=prompt,onValueChange={prompt=it},label={Text("Editing prompt")},modifier=Modifier.fillMaxWidth(),minLines=3)
        Text("Default quality: $quality")
        if(mode=="Batch") Text("Smart Pairing: "+if(pairing) "On" else "Off")
        Text("Generation unavailable until the provider integration is implemented.",style=MaterialTheme.typography.bodySmall)
       }
       "Results" -> Text("No results saved yet.")
       "Settings" -> {
        Text("Appearance")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ listOf("System","Light","Dark").forEach { value -> FilterChip(selected=theme==value,onClick={theme=value;prefs.edit().putString("theme",value).apply()},label={Text(value)}) } }
        Text("Default generation quality")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ listOf("1K","2K","4K").forEach { value -> FilterChip(selected=quality==value,onClick={quality=value;prefs.edit().putString("quality",value).apply()},label={Text(value)}) } }
        Row { Text("Smart Pairing",Modifier.weight(1f)); Switch(checked=pairing,onCheckedChange={pairing=it;prefs.edit().putBoolean("pairing",it).apply()}) }
       }
      }
     }
    }
   }
  }
 }
}
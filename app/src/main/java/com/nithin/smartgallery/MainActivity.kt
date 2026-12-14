package com.nithin.smartgallery

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

private data class MediaEntry(val uri: Uri, val isVideo: Boolean, val date: Long, val name: String)
private val Accent = Color(0xFFB8C7FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { SmartGalleryApp() } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartGalleryApp() {
    val context = LocalContext.current
    SideEffect { AppContextHolder.context = context.applicationContext }
    val prefs = remember { context.getSharedPreferences("smart_gallery", 0) }
    var tab by remember { mutableIntStateOf(0) }
    var permissionGranted by remember { mutableStateOf(hasMediaPermission()) }
    var media by remember { mutableStateOf(emptyList<MediaEntry>()) }
    var selected by remember { mutableStateOf<MediaEntry?>(null) }
    var albums by remember { mutableStateOf(prefs.getStringSet("albums", emptySet())?.toList() ?: emptyList()) }
    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    var showCreateAlbum by remember { mutableStateOf(false) }
    var albumName by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "system") ?: "system") }
    var showSettings by remember { mutableStateOf(false) }
    val useDarkTheme = when (themeMode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val permissions = if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        permissionGranted = result.values.any { it } || hasMediaPermission()
        if (permissionGranted) media = loadMedia()
    }
    LaunchedEffect(Unit) { if (permissionGranted) media = loadMedia() }
    val colors = if (useDarkTheme) darkColorScheme(
        primary = Color(0xFFE6B84F), secondary = Color(0xFF9BAED5), background = Color(0xFF101827),
        surface = Color(0xFF1B2638), onBackground = Color(0xFFF5F5F7), onSurface = Color(0xFFF5F5F7)
    ) else lightColorScheme(
        primary = Color(0xFF76551A), secondary = Color(0xFF465B82), background = Color(0xFFF7F8FC),
        surface = Color(0xFFFFFFFF), onBackground = Color(0xFF171923), onSurface = Color(0xFF171923)
    )
    val pageBackground = colors.background
    val panelColor = colors.surface
    MaterialTheme(colorScheme = colors) {
        Scaffold(containerColor = pageBackground,
            topBar = { TopAppBar(title = { Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.brand_logo), contentDescription = "Pettagam logo", modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)))
                Column(Modifier.padding(start = 10.dp)) { Text("பெட்டகம்", fontWeight = FontWeight.Bold); Text("PETTAGAM GALLERY", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.2.sp) }
            } }, actions = {
                IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings") }
                IconButton(onClick = { media = loadMedia(); refresh++ }) { Icon(Icons.Default.Refresh, "Refresh") }
            }, colors = TopAppBarDefaults.topAppBarColors(containerColor = pageBackground)) },
            bottomBar = { NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                listOf("Photos", "People", "Albums", "Videos").forEachIndexed { i, label ->
                    val icon = when(i) { 0 -> Icons.Default.PhotoLibrary; 1 -> Icons.Default.Face; 2 -> Icons.Default.Collections; else -> Icons.Default.Movie }
                    NavigationBarItem(selected = tab == i, onClick = { tab = i; selectedAlbum = null }, icon = { Icon(icon, null) }, label = { Text(label) })
                }
            } }
        ) { padding ->
            Column(Modifier.fillMaxSize().background(pageBackground).padding(padding).padding(horizontal = 12.dp)) {
                if (!permissionGranted) {
                    Spacer(Modifier.height(48.dp)); Text("Your gallery, in one place", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Allow access to display photos and videos stored on this device. Your media is not uploaded.", modifier = Modifier.padding(vertical = 14.dp), color = Color.LightGray)
                    Button(onClick = { permissionLauncher.launch(permissions) }) { Text("Grant media access") }
                } else when(tab) {
                    0 -> MediaGrid(media.filter { !it.isVideo }, onSelect = { selected = it }, favoritesOnly = false, prefs = prefs)
                    1 -> PeopleInfo(media.filter { !it.isVideo })
                    2 -> {
                        if (selectedAlbum == null) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Your albums", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 14.dp))
                                FilledTonalButton(onClick = { showCreateAlbum = true }) { Icon(Icons.Default.Add, null); Text(" New album") }
                            }
                            AlbumCard("All photos", "${media.count { !it.isVideo }} items", Icons.Default.PhotoLibrary) { selectedAlbum = "All photos" }
                            AlbumCard("All videos", "${media.count { it.isVideo }} items", Icons.Default.Movie) { selectedAlbum = "All videos" }
                            AlbumCard("Favourites", "Saved photos", Icons.Default.Favorite) { selectedAlbum = "Favourites" }
                            albums.forEach { name -> AlbumCard(name, "Personal album", Icons.Default.Folder) { selectedAlbum = name } }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = { selectedAlbum = null }) { Icon(Icons.Default.ArrowBack, "Back") }; Text(selectedAlbum!!, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                            val chosen = when(selectedAlbum) {
                                "All photos" -> media.filter { !it.isVideo }
                                "All videos" -> media.filter { it.isVideo }
                                "Favourites" -> media.filter { prefs.getBoolean("fav_${it.uri}", false) }
                                else -> media.filter { prefs.getStringSet("album_${selectedAlbum}", emptySet())?.contains(it.uri.toString()) == true }
                            }
                            MediaGrid(chosen, onSelect = { selected = it }, favoritesOnly = false, prefs = prefs)
                        }
                    }
                    else -> MediaGrid(media.filter { it.isVideo }, onSelect = { selected = it }, favoritesOnly = false, prefs = prefs)
                }
            }
        }
    }
    if (showSettings) AlertDialog(
        onDismissRequest = { showSettings = false },
        title = { Text("Appearance") },
        text = { Column {
            Text("Choose how Pettagam looks on this device.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
            listOf("system" to "System default", "light" to "Light mode", "dark" to "Dark mode").forEach { (value, label) ->
                Row(Modifier.fillMaxWidth().clickable { themeMode = value; prefs.edit().putString("theme_mode", value).apply() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = themeMode == value, onClick = { themeMode = value; prefs.edit().putString("theme_mode", value).apply() })
                    Text(label, modifier = Modifier.padding(start = 8.dp))
                }
            }
        } },
        confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Done") } }
    )
    if (selected != null) MediaViewer(media, selected!!, { selected = it }, { selected = null }, prefs, albums)
    if (showCreateAlbum) AlertDialog(onDismissRequest = { showCreateAlbum = false }, title = { Text("Create album") }, text = { OutlinedTextField(value = albumName, onValueChange = { albumName = it }, label = { Text("Album name") }, singleLine = true) }, confirmButton = { TextButton(onClick = { val n = albumName.trim(); if(n.isNotEmpty() && n !in albums) { albums = albums + n; prefs.edit().putStringSet("albums", albums.toSet()).apply() }; albumName = ""; showCreateAlbum = false }) { Text("Create") } }, dismissButton = { TextButton(onClick = { showCreateAlbum = false }) { Text("Cancel") } })
}

@Composable
private fun MediaGrid(items: List<MediaEntry>, onSelect: (MediaEntry) -> Unit, favoritesOnly: Boolean, prefs: android.content.SharedPreferences) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(if(items.firstOrNull()?.isVideo == true) "Videos" else "Photos", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
        Text("${items.size} items", color = Color.Gray, fontSize = 12.sp)
    }
    if(items.isEmpty()) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Nothing here yet", color = Color.Gray) }; return }
    LazyVerticalGrid(columns = GridCells.Adaptive(112.dp), contentPadding = PaddingValues(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(items, key = { it.uri.toString() }) { item ->
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable { onSelect(item) }) {
                AsyncImage(model = item.uri, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if(item.isVideo) Box(Modifier.align(Alignment.Center).size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha=.58f)), contentAlignment = Alignment.Center) { Icon(Icons.Default.PlayArrow, null, tint = Color.White) }
                if(prefs.getBoolean("fav_${item.uri}", false)) Icon(Icons.Default.Favorite, null, tint = Color(0xFFFF6685), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(17.dp))
            }
        }
    }
}

@Composable
private fun MediaViewer(all: List<MediaEntry>, entry: MediaEntry, onSelect: (MediaEntry) -> Unit, onClose: () -> Unit, prefs: android.content.SharedPreferences, albums: List<String>) {
    if(entry.isVideo) { VideoDialog(entry.uri, onClose); return }
    var scale by remember(entry.uri) { mutableFloatStateOf(1f) }
    var rotation by remember(entry.uri) { mutableFloatStateOf(0f) }
    var showAlbumPicker by remember { mutableStateOf(false) }
    val photos = all.filter { !it.isVideo }; val index = photos.indexOfFirst { it.uri == entry.uri }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, null, tint = Color.White) }
                Column(Modifier.weight(1f)) { Text(entry.name, color = Color.White, maxLines = 1); Text("${index + 1} of ${photos.size}", color = Color.Gray, fontSize = 11.sp) }
                IconButton(onClick = { prefs.edit().putBoolean("fav_${entry.uri}", !prefs.getBoolean("fav_${entry.uri}", false)).apply() }) { Icon(Icons.Default.Favorite, null, tint = if(prefs.getBoolean("fav_${entry.uri}", false)) Color(0xFFFF6685) else Color.White) }
                IconButton(onClick = { showAlbumPicker = true }) { Icon(Icons.Default.AddToPhotos, null, tint = Color.White) }
                IconButton(onClick = { rotation += 90f }) { Icon(Icons.Default.RotateRight, null, tint = Color.White) }
            }
            Box(Modifier.weight(1f).fillMaxWidth().pointerInput(entry.uri) { detectTransformGestures { _, _, zoom, _ -> scale = (scale * zoom).coerceIn(1f, 5f) } }, contentAlignment = Alignment.Center) {
                AsyncImage(model = entry.uri, contentDescription = entry.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale, rotationZ = rotation).pointerInput(index) { })
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = index > 0, onClick = { onSelect(photos[index - 1]) }) { Icon(Icons.Default.ChevronLeft, null); Text("Previous") }
                TextButton(onClick = { scale = 1f; rotation = 0f }) { Text("Reset view") }
                TextButton(enabled = index >= 0 && index < photos.lastIndex, onClick = { onSelect(photos[index + 1]) }) { Text("Next"); Icon(Icons.Default.ChevronRight, null) }
            }
        }
    }
    if(showAlbumPicker) AlertDialog(onDismissRequest = { showAlbumPicker = false }, title = { Text("Add to album") }, text = { Column { if(albums.isEmpty()) Text("Create an album first."); albums.forEach { name -> TextButton(onClick = { val key = "album_$name"; val set = prefs.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf(); set.add(entry.uri.toString()); prefs.edit().putStringSet(key, set).apply(); showAlbumPicker = false }) { Text(name) } } } }, confirmButton = { TextButton(onClick = { showAlbumPicker = false }) { Text("Close") } })
}

@Composable
private fun VideoDialog(uri: Uri, onClose: () -> Unit) {
    val context = LocalContext.current
    val player = remember(uri) { ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(uri)); prepare(); playWhenReady = true } }
    DisposableEffect(player) { onDispose { player.release() } }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            AndroidView(factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } }, modifier = Modifier.fillMaxWidth().aspectRatio(16f/9f))
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopStart).padding(12.dp).background(Color.Black.copy(alpha=.5f), CircleShape)) { Icon(Icons.Default.Close, "Close", tint = Color.White) }
        }
    }
}

@Composable
private fun AlbumCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = Accent, modifier = Modifier.size(30.dp)); Column(Modifier.padding(start = 14.dp).weight(1f)) { Text(title, fontWeight = FontWeight.SemiBold); Text(subtitle, color = Color.Gray, fontSize = 12.sp) }; Icon(Icons.Default.ChevronRight, null, tint = Color.Gray) }
    }
}

@Composable
private fun PeopleInfo(images: List<MediaEntry>) {
    var scanned by remember { mutableIntStateOf(0) }; var faces by remember { mutableIntStateOf(0) }; var scanning by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val detector = remember { FaceDetection.getClient(FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE).build()) }
    DisposableEffect(Unit) { onDispose { detector.close() } }
    Column(Modifier.fillMaxSize()) {
        Text("People", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 14.dp))
        Text("Finds faces locally on your phone. Face detection does not identify or group the same person across different photos.", color = Color.LightGray)
        Button(enabled = !scanning && images.isNotEmpty(), onClick = {
            scanning = true; scanned = 0; faces = 0; val sample = images.take(100)
            fun next(i: Int) { if(i >= sample.size) { scanning = false; return }; try { detector.process(InputImage.fromFilePath(context, sample[i].uri)).addOnSuccessListener { faces += it.size; scanned = i+1; next(i+1) }.addOnFailureListener { scanned = i+1; next(i+1) } } catch(_: Exception) { scanned = i+1; next(i+1) } }
            next(0)
        }, modifier = Modifier.padding(top = 16.dp)) { Text(if(scanning) "Scanning…" else "Scan for faces") }
        if(scanning || scanned > 0) LinearProgressIndicator(progress = if(images.isEmpty()) 0f else scanned.toFloat()/minOf(images.size,100), modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
        if(scanning || scanned > 0) Text("Scanned $scanned / ${minOf(images.size,100)} photos · $faces faces detected", modifier = Modifier.padding(top = 8.dp))
        Card(Modifier.fillMaxWidth().padding(top = 18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Text("Person recognition and automatic people albums are not included yet. This build reports detected face counts without guessing identities.", modifier = Modifier.padding(16.dp), color = Color.LightGray) }
    }
}

private fun hasMediaPermission(): Boolean {
    val c = AppContextHolder.context ?: return false
    return if(Build.VERSION.SDK_INT >= 33) ContextCompat.checkSelfPermission(c, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(c, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED else ContextCompat.checkSelfPermission(c, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
}
private object AppContextHolder { var context: android.content.Context? = null }
private fun loadMedia(): List<MediaEntry> {
    val c = AppContextHolder.context ?: return emptyList(); val resolver = c.contentResolver; val result = mutableListOf<MediaEntry>()
    fun read(collection: Uri, video: Boolean) { val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.DISPLAY_NAME); val cursor: Cursor? = resolver.query(collection, projection, null, null, "${MediaStore.MediaColumns.DATE_ADDED} DESC"); cursor?.use { cur -> val id = cur.getColumnIndexOrThrow(MediaStore.MediaColumns._ID); val date = cur.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED); val name = cur.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME); while(cur.moveToNext()) result += MediaEntry(ContentUris.withAppendedId(collection,cur.getLong(id)),video,cur.getLong(date),cur.getString(name) ?: "") } }
    read(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,false); read(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,true); return result.sortedByDescending { it.date }
}

package com.example.artmatch

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.rememberAsyncImagePainter
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PhotoAppTheme {
                SimplePhotoApp()
            }
        }
    }
}

@Composable
fun SimplePhotoApp() {
    var currentPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var galleryUri by remember { mutableStateOf<Uri?>(null) }
    val context = LocalContext.current

    // Create photo URI only when needed
    val takePhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            currentPhotoUri?.let { uri ->
                // Save to gallery after successful capture
                galleryUri = saveImageToGallery(context, uri)
            }
        } else {
            currentPhotoUri = null
            galleryUri = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "ArtMatch",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        // Display image
        if (currentPhotoUri != null) {
            Image(
                painter = rememberAsyncImagePainter(currentPhotoUri),
                contentDescription = "Captured photo",
                modifier = Modifier
                    .size(300.dp)
                    .padding(16.dp),
                contentScale = ContentScale.Crop
            )
            Text("Photo captured successfully!", style = MaterialTheme.typography.bodyMedium)

            // Show save status
            if (galleryUri != null) {
                Text("Saved to Gallery", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            } else {
                Text("Failed to save to Gallery", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        } else {
            Image(
                painter = painterResource(id = android.R.drawable.ic_menu_camera),
                contentDescription = "Camera placeholder",
                modifier = Modifier.size(200.dp)
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                // Create a new file and URI for each photo
                val photoUri = createImageUri(context)
                if (photoUri != null) {
                    takePhotoLauncher.launch(photoUri)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Take Photo & Save to Gallery")
        }

        currentPhotoUri?.let { uri ->
            Spacer(modifier = Modifier.height(16.dp))
            DebugFileInfo(uri, galleryUri)
        }
    }
}

private fun createImageUri(context: Context): Uri? {
    return try {
        val contentValues = ContentValues().apply {
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            put(MediaStore.Images.Media.DISPLAY_NAME, "IMG_${timeStamp}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ArtMatch")
        }

        context.contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues
        )
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

private fun createImageFileUri(context: Context): Uri? {
    return try {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val storageDir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
        val imageFile = File.createTempFile(
            "JPEG_${timeStamp}_",
            ".jpg",
            storageDir
        ).apply {
            createNewFile()
        }

        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
private fun saveImageToGallery(context: Context, imageUri: Uri): Uri? {
    return try {
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.IS_PENDING, 0)
        }
        context.contentResolver.update(imageUri, contentValues, null, null)
        imageUri
    } catch (e: Exception) {
        e.printStackTrace()

        try {
            copyImageToGallery(context, imageUri)
        } catch (e2: Exception) {
            e2.printStackTrace()
            null
        }
    }
}

private fun copyImageToGallery(context: Context, sourceUri: Uri): Uri? {
    return try {
        val contentValues = ContentValues().apply {
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            put(MediaStore.Images.Media.DISPLAY_NAME, "IMG_${timeStamp}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ArtMatch")
        }

        val contentResolver = context.contentResolver
        val destinationUri = contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues
        )

        if (destinationUri != null) {
            contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                contentResolver.openOutputStream(destinationUri)?.use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            destinationUri
        } else {
            null
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

@Composable
fun DebugFileInfo(imageUri: Uri, galleryUri: Uri?) {
    val context = LocalContext.current

    Column(
        horizontalAlignment = Alignment.Start,
        modifier = Modifier.padding(8.dp)
    ) {
        Text("Image URI: ${imageUri.lastPathSegment}", style = MaterialTheme.typography.bodySmall)

        galleryUri?.let { uri ->
            Text("Gallery URI: ${uri.lastPathSegment}", style = MaterialTheme.typography.bodySmall)
        }
            val fileDescriptor = context.contentResolver.openFileDescriptor(imageUri, "r")
            fileDescriptor?.use { fd ->
                val size = fd.statSize
                Text("File size: $size bytes", style = MaterialTheme.typography.bodySmall)
            }
    }
}

@Composable
fun PhotoAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(content = content)
}
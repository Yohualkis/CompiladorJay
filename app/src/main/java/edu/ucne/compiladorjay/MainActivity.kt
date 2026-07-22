package edu.ucne.compiladorjay

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import edu.ucne.compiladorjay.ui.theme.CompiladorJayTheme
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        System.setOut(
            java.io.PrintStream(
                java.io.FileOutputStream(java.io.FileDescriptor.out),
                true,
                "UTF-8"
            )
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {

            if (!Environment.isExternalStorageManager()) {

                val intent = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName")
                )

                startActivity(intent)

            } else {

                buscarArchivoJay()

            }

        } else {

            buscarArchivoJay()

        }

        setContent {
            CompiladorJayTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { it ->
                    it
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) {
                buscarArchivoJay()
            }
        }
    }

    private fun buscarArchivoJay() {

        val downloads = Environment.getExternalStoragePublicDirectory(
            Environment.DIRECTORY_DOWNLOADS
        )

        val archivo = downloads
            .walkTopDown()
            .firstOrNull {
                it.isFile && it.extension.equals("jay", true)
            }

        if (archivo != null) {

            println("Encontrado:")
            println(archivo.absolutePath)

            compilarArchivo(archivo.absolutePath)

        } else {

            println("No existe ningún archivo .jay en Downloads.")

        }
    }
}
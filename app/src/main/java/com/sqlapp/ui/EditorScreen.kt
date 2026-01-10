package com.sqlapp.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.provider.OpenableColumns
import com.sqlapp.editor.UndoManager
import com.sqlapp.io.FileHandler
import com.sqlapp.io.SqlEncoding
import com.sqlapp.sql.SqlFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(initialUri: Uri? = null) {
    val context = LocalContext.current
    val activity = context.findActivity()
    var textState by remember { mutableStateOf(TextFieldValue("")) }
    var currentFile by remember { mutableStateOf<Uri?>(null) }
    
    val undoManager = remember { UndoManager() }
    val syntaxHighlightTransformation = remember { SqlSyntaxHighlightTransformation() }

    var isLoading by remember { mutableStateOf(false) }
    var errorDialogMessage by remember { mutableStateOf<String?>(null) }

    // Effect to load initial URI
    LaunchedEffect(initialUri) {
        initialUri?.let { uri ->
            currentFile = uri
            isLoading = true
            try {
                val content = withContext(Dispatchers.IO) {
                    FileHandler.readFile(context, uri, SqlEncoding.UTF8)
                }
                undoManager.clear()
                textState = TextFieldValue(content)
                undoManager.pushState(content)
            } catch (e: Exception) {
                errorDialogMessage = "读取文件错误: ${e.message}"
            } finally {
                isLoading = false
            }
        }
    }

    var selectedEncoding by remember { mutableStateOf(SqlEncoding.UTF8) }
    var showEncodingDialog by remember { mutableStateOf(false) }
    var showSaveConfirmDialog by remember { mutableStateOf(false) }
    var showCloseConfirmDialog by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    // File Open Launcher - Change to OpenDocument for persistent write access
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            currentFile = it
            isLoading = true
            scope.launch {
                try {
                    // Try to take persistable permission if supported
                    try {
                        context.contentResolver.takePersistableUriPermission(
                            it,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    } catch (e: Exception) {
                        // Not all providers support persistable permissions
                    }

                    val content = withContext(Dispatchers.IO) {
                        FileHandler.readFile(context, it, selectedEncoding)
                    }
                    undoManager.clear()
                    textState = TextFieldValue(content)
                    undoManager.pushState(content)
                } catch (e: Exception) {
                    errorDialogMessage = "打开文件错误: ${e.message}"
                } finally {
                    isLoading = false
                }
            }
        }
    }

    // Save File logic
    fun saveFile(uri: Uri?) {
        uri?.let {
            try {
                context.contentResolver.openOutputStream(it, "rwt")?.use { outputStream ->
                    val content = textState.text
                    if (selectedEncoding == SqlEncoding.UTF8_BOM) {
                        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
                        outputStream.write(bom)
                    }
                    outputStream.write(content.toByteArray(java.nio.charset.Charset.forName(selectedEncoding.charsetName)))
                }
                errorDialogMessage = "保存成功"
            } catch (e: Exception) {
                errorDialogMessage = "保存文件错误: ${e.message}"
            }
        }
    }

    val saveAsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        uri?.let {
            currentFile = it
            saveFile(it)
        }
    }

    fun prepareSaveAs() {
        val originalName = getFileName(context, currentFile)
        val newName = if (currentFile != null) {
            val extension = if (originalName.contains(".")) originalName.substringAfterLast(".") else "sql"
            val nameWithoutExtension = originalName.substringBeforeLast(".")
            "${nameWithoutExtension}_1.${extension}"
        } else {
            "docum.sql"
        }
        saveAsLauncher.launch(newName)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SQL 编辑器", style = MaterialTheme.typography.titleMedium) },
                actions = {
                    IconButton(onClick = {
                        isLandscape = !isLandscape
                        activity?.requestedOrientation = if (isLandscape) 
                            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE 
                        else 
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }) {
                        Icon(if (isLandscape) Icons.Default.StayCurrentPortrait else Icons.Default.StayCurrentLandscape, contentDescription = "旋转屏幕")
                    }
                    IconButton(onClick = { showEncodingDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "编码设置")
                    }
                }
            )
        },
        bottomBar = {
            BottomAppBar(
                actions = {
                    IconButton(onClick = { openLauncher.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Default.FileOpen, contentDescription = "打开")
                    }
                    IconButton(enabled = currentFile != null || textState.text.isNotEmpty(), onClick = { 
                        showCloseConfirmDialog = true 
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "关闭")
                    }
                    IconButton(onClick = { 
                        if (currentFile != null) {
                            showSaveConfirmDialog = true
                        } else {
                            prepareSaveAs()
                        }
                    }) {
                        Icon(Icons.Default.Save, contentDescription = "保存")
                    }
                    IconButton(onClick = { prepareSaveAs() }) {
                        Icon(Icons.Default.SaveAs, contentDescription = "另存为")
                    }
                    // VerticalDivider might not be available in older M3, using a Spacer or a manual Box
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().padding(vertical = 8.dp))
                    
                    IconButton(enabled = undoManager.canUndo(), onClick = {
                        val prev = undoManager.undo(textState.text)
                        if (prev != null) {
                            textState = TextFieldValue(prev)
                        }
                        undoManager.finishOperation()
                    }) {
                        Icon(Icons.Default.Undo, contentDescription = "撤销")
                    }
                    IconButton(enabled = undoManager.canRedo(), onClick = {
                        val next = undoManager.redo(textState.text)
                        if (next != null) {
                            textState = TextFieldValue(next)
                        }
                        undoManager.finishOperation()
                    }) {
                        Icon(Icons.Default.Redo, contentDescription = "重做")
                    }
                },
                floatingActionButton = {
                    FloatingActionButton(onClick = {
                        isLoading = true
                        scope.launch {
                            try {
                                val selection = textState.selection
                                val originalText = textState.text
                                
                                if (!selection.collapsed) {
                                    // Format only selection
                                    val selectedText = originalText.substring(selection.start, selection.end)
                                    val formattedSelection = withContext(Dispatchers.Default) {
                                        SqlFormatter.format(selectedText)
                                    }
                                    val newText = StringBuilder(originalText)
                                        .replace(selection.start, selection.end, formattedSelection)
                                        .toString()
                                    
                                    undoManager.pushState(originalText)
                                    textState = TextFieldValue(
                                        text = newText,
                                        selection = androidx.compose.ui.text.TextRange(selection.start, selection.start + formattedSelection.length)
                                    )
                                } else {
                                    // Format entire document
                                    val formatted = withContext(Dispatchers.Default) {
                                        SqlFormatter.format(originalText)
                                    }
                                    undoManager.pushState(originalText)
                                    textState = TextFieldValue(formatted)
                                }
                            } catch (e: Exception) {
                                errorDialogMessage = "格式化错误: ${e.message}"
                            } finally {
                                isLoading = false
                            }
                        }
                    }) {
                        Icon(Icons.Default.FormatAlignLeft, contentDescription = "格式化")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            BasicTextField(
                value = textState,
                onValueChange = {
                    textState = it
                },
                modifier = Modifier.fillMaxSize().padding(8.dp),
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                visualTransformation = syntaxHighlightTransformation,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Default
                )
            )

            // Debounced undo state saving
            LaunchedEffect(textState.text) {
                delay(500)
                undoManager.pushState(textState.text)
            }
        }
    }

    if (showCloseConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showCloseConfirmDialog = false },
            title = { Text("确认关闭") },
            text = { Text("您确定要关闭当前文件并清空编辑器吗？未保存的修改将会丢失。") },
            confirmButton = {
                TextButton(onClick = {
                    showCloseConfirmDialog = false
                    currentFile = null
                    textState = TextFieldValue("")
                    undoManager.clear()
                }) {
                    Text("确定关闭")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseConfirmDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showSaveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSaveConfirmDialog = false },
            title = { Text("确认保存") },
            text = { Text("您是否要覆盖原文件？") },
            confirmButton = {
                TextButton(onClick = {
                    showSaveConfirmDialog = false
                    saveFile(currentFile)
                }) {
                    Text("覆盖")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSaveConfirmDialog = false
                    prepareSaveAs()
                }) {
                    Text("另存为...")
                }
            }
        )
    }

    if (errorDialogMessage != null) {
        AlertDialog(
            onDismissRequest = { errorDialogMessage = null },
            title = { Text(if (errorDialogMessage == "保存成功") "提示" else "错误") },
            text = { Text(errorDialogMessage ?: "") },
            confirmButton = {
                TextButton(onClick = { errorDialogMessage = null }) {
                    Text("确定")
                }
            }
        )
    }

    if (showEncodingDialog) {
        AlertDialog(
            onDismissRequest = { showEncodingDialog = false },
            title = { Text("选择编码格式") },
            text = {
                Column {
                    SqlEncoding.values().forEach { encoding ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(8.dp)
                        ) {
                            RadioButton(
                                selected = selectedEncoding == encoding,
                                onClick = { selectedEncoding = encoding }
                            )
                            Text(encoding.displayName, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { 
                    showEncodingDialog = false
                    // Auto-reload current file with new encoding
                    currentFile?.let { uri ->
                        isLoading = true
                        scope.launch {
                            try {
                                val content = withContext(Dispatchers.IO) {
                                    FileHandler.readFile(context, uri, selectedEncoding)
                                }
                                undoManager.clear()
                                textState = TextFieldValue(content)
                                undoManager.pushState(content)
                            } catch (e: Exception) {
                                errorDialogMessage = "重载文件错误: ${e.message}"
                            } finally {
                                isLoading = false
                            }
                        }
                    }
                }) {
                    Text("确定")
                }
            }
        )
    }
}

fun getFileName(context: Context, uri: Uri?): String {
    if (uri == null) return "docum.sql"
    var result: String? = null
    if (uri.scheme == "content") {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        try {
            if (cursor != null && cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index != -1) result = cursor.getString(index)
            }
        } finally {
            cursor?.close()
        }
    }
    if (result == null) {
        result = uri.path
        val cut = result?.lastIndexOf('/') ?: -1
        if (cut != -1) {
            result = result?.substring(cut + 1)
        }
    }
    return result ?: "docum.sql"
}

fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

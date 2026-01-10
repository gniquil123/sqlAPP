package com.sqlapp.editor

import androidx.compose.runtime.mutableStateListOf

class UndoManager {
    private val undoStack = mutableStateListOf<String>()
    private val redoStack = mutableStateListOf<String>()
    private var isUndoingOrRedoing = false

    fun pushState(state: String) {
        if (isUndoingOrRedoing) return
        if (undoStack.isNotEmpty() && undoStack.last() == state) return
        undoStack.add(state)
        if (undoStack.size > 100) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun undo(currentState: String): String? {
        if (undoStack.isEmpty()) return null
        
        val lastState = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(currentState)
        
        isUndoingOrRedoing = true
        return lastState
    }

    fun redo(currentState: String): String? {
        if (redoStack.isEmpty()) return null
        val nextState = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(currentState)
        isUndoingOrRedoing = true
        return nextState
    }
    
    fun finishOperation() {
        isUndoingOrRedoing = false
    }
    
    fun canUndo() = undoStack.isNotEmpty()
    fun canRedo() = redoStack.isNotEmpty()

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        isUndoingOrRedoing = false
    }
}

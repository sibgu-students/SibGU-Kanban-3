package com.students.sibgukanban.ui


internal enum class TaskCommand(val rpcValue: String) {
    CLAIM("claim"),
    FINISH("finish"),
    REOPEN("reopen"),
    RESTORE("restore"),
    DELETE("delete"),
    HIDE("hide"),
    RELEASE("release"),
    FORCE_RELEASE("force_release"),
    RESET("reset"),
}

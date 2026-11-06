import gui.FacultyApplication

/**
 * Main entry point that starts the [FacultyApplication]
 *
 * Once the application is closed, it prints a message indicating the end of the application.
 */
fun main() {
    FacultyApplication().show()
    println("Application ended. Goodbye")
}
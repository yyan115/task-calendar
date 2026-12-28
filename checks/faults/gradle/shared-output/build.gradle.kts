tasks.register("first") {
    group = "a"
    description = "a"
    outputs.file(layout.buildDirectory.file("report.txt"))
}
tasks.register("second") {
    group = "a"
    description = "a"
    outputs.file(layout.buildDirectory.file("report.txt"))
}

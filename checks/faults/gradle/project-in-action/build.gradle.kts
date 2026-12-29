tasks.named("jar") {
    doLast {
        println(project.name)
    }
}

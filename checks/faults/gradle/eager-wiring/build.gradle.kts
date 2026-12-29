tasks.named<Copy>("copy") {
    from(tasks.named<Jar>("jar").get().archiveFile)
}

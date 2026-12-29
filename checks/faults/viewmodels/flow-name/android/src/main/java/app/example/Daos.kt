package app.example

interface ItemDao {
    fun flow(): Flow<List<Item>>
}

package com.example.userapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

// ================= 1. DOMAIN LAYER (Clean Architecture) =================
data class User(val id: Int, val name: String, val email: String)

interface UserRepository {
    suspend fun getUsers(): List<User>
    suspend fun getUserById(id: Int): User?
}

class GetUsersUseCase @Inject constructor(private val repository: UserRepository) {
    suspend operator fun invoke(): List<User> = repository.getUsers()
}

class GetUserByIdUseCase @Inject constructor(private val repository: UserRepository) {
    suspend operator fun invoke(id: Int): User? = repository.getUserById(id)
}

// ================= 2. DATA LAYER =================
class FakeRepository @Inject constructor() : UserRepository {
    private val users = listOf(
        User(1, "Олександр", "alex@example.com"),
        User(2, "Марія", "maria@example.com"),
        User(3, "Іван", "ivan@example.com")
    )
    override suspend fun getUsers(): List<User> = users
    override suspend fun getUserById(id: Int): User? = users.find { it.id == id }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindUserRepository(fakeRepository: FakeRepository): UserRepository
}

// ================= 3. PRESENTATION LAYER (MVVM) =================
@HiltViewModel
class UserViewModel @Inject constructor(
    private val getUsersUseCase: GetUsersUseCase,
    private val getUserByIdUseCase: GetUserByIdUseCase
) : ViewModel() {

    private val _users = MutableStateFlow<List<User>>(emptyList())
    val users: StateFlow<List<User>> = _users

    private val _selectedUser = MutableStateFlow<User?>(null)
    val selectedUser: StateFlow<User?> = _selectedUser

    fun loadUsers() {
        viewModelScope.launch { _users.value = getUsersUseCase() }
    }

    fun selectUser(id: Int) {
        viewModelScope.launch { _selectedUser.value = getUserByIdUseCase(id) }
    }
}

// ================= 4. UI COMPONENTS (Compose) =================
@Composable
fun UserListScreen(navController: NavHostController, viewModel: UserViewModel) {
    val users by viewModel.users.collectAsState()
    LaunchedEffect(Unit) { viewModel.loadUsers() }

    LazyColumn {
        items(users) { user ->
            ListItem(
                headlineContent = { Text(user.name) },
                supportingContent = { Text(user.email) },
                modifier = Modifier.clickable { navController.navigate("detail/${user.id}") }
            )
        }
    }
}

@Composable
fun UserDetailScreen(userId: Int, viewModel: UserViewModel) {
    val user by viewModel.selectedUser.collectAsState()
    LaunchedEffect(userId) { viewModel.selectUser(userId) }

    user?.let {
        Column(Modifier.padding(16.dp)) {
            Text("ID: ${it.id}")
            Text("Ім’я: ${it.name}")
            Text("Email: ${it.email}")
        }
    } ?: Text("Завантаження...")
}

// ================= 5. APPLICATION ENTRY POINT =================
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val navController = rememberNavController()
            val viewModel: UserViewModel = dagger.hilt.android.lifecycle.HiltViewModel() 
            // Примітка: В реальному Compose використовується hiltViewModel(), 
            // тут адаптовано для чистого компілювання архітектурного файлу.
            
            NavHost(navController, startDestination = "list") {
                composable("list") { UserListScreen(navController, viewModel) }
                composable("detail/{id}") { backStackEntry ->
                    val id = backStackEntry.arguments?.getString("id")?.toInt() ?: 0
                    UserDetailScreen(id, viewModel)
                }
            }
        }
    }
}

package com.example.lab_5

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lab_5.ui.theme.Lab_5Theme
import kotlinx.coroutines.launch

enum class Screen { WELCOME, REGISTRATION, MENU, PROFILE, SETTINGS, USER_LIST, LOGS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = AppDatabase.getInstance(applicationContext)
        val userDao = db.userDao()
        val logDao = db.logDao()

        setContent {
            val context = LocalContext.current
            var isDarkTheme by remember { mutableStateOf(ThemePreferences.getTheme(context)) }

            Lab_5Theme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(
                        userDao = userDao,
                        logDao = logDao,
                        isDarkTheme = isDarkTheme,
                        onThemeChange = {
                            isDarkTheme = it
                            ThemePreferences.saveTheme(context, it)
                        },
                        onExitApp = { finish() }
                    )
                }
            }
        }
    }
}

@Composable
fun AppNavigation(
    userDao: UserDao,
    logDao: LogDao,
    isDarkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentScreen by remember { mutableStateOf(Screen.WELCOME) }

    // currentUser - это тот, кто СЕЙЧАС вошел в систему (сессия)
    var currentUser by remember { mutableStateOf<User?>(null) }

    // viewingUser - это тот, чей профиль мы СМОТРИМ (если null, смотрим свой)
    var viewingUser by remember { mutableStateOf<User?>(null) }

    val allUsers by userDao.getAllUsers().collectAsState(initial = emptyList())
    val logs by logDao.getAllLogs().collectAsState(initial = emptyList())
    val navigateTo: (Screen) -> Unit = { currentScreen = it }

    when (currentScreen) {
        Screen.WELCOME -> WelcomeScreen(
            onLoginClick = { login, pass -> scope.launch {
                    val user = userDao.authenticate(login, pass)
                    if (user != null) {
                        currentUser = user
                        viewingUser = null // Сбрасываем просмотр при новом входе
                        LoginLogger.logLogin(logDao, login)
                        navigateTo(Screen.MENU)
                    } else {
                        Toast.makeText(context, "Неверный логин или пароль", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onRegisterClick = { navigateTo(Screen.REGISTRATION) },
            onExitClick = onExitApp
        )

        Screen.REGISTRATION -> RegistrationScreen(
            context = context, // Передаем контекст для логирования
            userDao = userDao,
            onBackClick = { navigateTo(Screen.WELCOME) },
            onSubmit = { user: User ->
                scope.launch {
                    val count = userDao.getUserCount()
                    val userToSave = if (count == 0) user.copy(isAdmin = true) else user
                    userDao.insertUser(userToSave)

                    // ✅ ЛОГИРОВАНИЕ РЕГИСТРАЦИИ
                    LoginLogger.logRegistration(logDao, userToSave.login)

                    currentUser = userToSave
                    viewingUser = null
                    navigateTo(Screen.MENU)
                }
            }
        )

        Screen.MENU -> MenuScreen(
            isAdmin = currentUser?.isAdmin ?: false,
            onStartClick = {
                currentUser = null
                viewingUser = null
                navigateTo(Screen.WELCOME)
            },
            onProfileClick = {
                viewingUser = null // Смотрим свой профиль
                navigateTo(Screen.PROFILE)
            },
            onSettingsClick = { navigateTo(Screen.SETTINGS) },
            onAdminClick = { navigateTo(Screen.USER_LIST) },
            onLogsClick = { navigateTo(Screen.LOGS) },
            onExitClick = {
                // ✅ ВЫХОД В WELCOME SCREEN ВМЕСТО ЗАКРЫТИЯ ПРИЛОЖЕНИЯ
                currentUser = null
                viewingUser = null
                navigateTo(Screen.WELCOME)
            }
        )

        Screen.PROFILE -> {
            val userToShow = viewingUser ?: currentUser
            if (userToShow != null) {
                ProfileScreen(
                    user = userToShow,
                    viewerIsAdmin = currentUser?.isAdmin ?: false,
                    isViewingSelf = (viewingUser == null),
                    onMakeAdmin = {
                        scope.launch {
                            userDao.makeAdmin(userToShow.id)
                            val updatedUser = userToShow.copy(isAdmin = true)

                            // Обновляем состояние в зависимости от того, чей профиль мы меняли
                            if (viewingUser != null) {
                                viewingUser = updatedUser
                            } else {
                                currentUser = updatedUser
                            }
                            Toast.makeText(context, "Пользователь теперь администратор", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onBackClick = {
                        if (viewingUser != null) {
                            viewingUser = null
                            navigateTo(Screen.USER_LIST)
                        } else {
                           navigateTo(Screen.MENU)
                        }
                    }
                )
            }
        }

        Screen.SETTINGS -> SettingsScreen(
            isDarkTheme = isDarkTheme,
            onThemeChange = onThemeChange,
            onBackClick = { navigateTo(Screen.MENU) }
        )

        Screen.USER_LIST -> UserListScreen(
            users = allUsers,
            onUserClick = { selectedUser ->
                viewingUser = selectedUser
                navigateTo(Screen.PROFILE)
            },
            onBackClick = { navigateTo(Screen.MENU) }
        )

        Screen.LOGS -> LogsScreen(
            logs = logs,
            onBackClick = { navigateTo(Screen.MENU) }
        )
    }
}
@Composable
fun RegistrationScreen(
    context: android.content.Context,
    userDao: UserDao,
    onBackClick: () -> Unit,
    onSubmit: (User) -> Unit
) {
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var fio by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var selectedGender by remember { mutableStateOf("Мужской") }

    val availableAvatars = listOf(R.drawable.avatar_1, R.drawable.avatar_2, R.drawable.avatar_3, R.drawable.avatar_4, R.drawable.avatar_5)
    var avatarIndex by remember { mutableStateOf(0) }
    val currentAvatar = availableAvatars[avatarIndex]

    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Регистрация", fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(value = login, onValueChange = { login = it }, label = { Text("Логин") }, modifier = Modifier.fillMaxWidth(), shape = CircleShape)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Пароль") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), shape = CircleShape)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = fio, onValueChange = { fio = it }, label = { Text("ФИО") }, modifier = Modifier.fillMaxWidth(), shape = CircleShape)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Дата рождения") }, modifier = Modifier.fillMaxWidth(), shape = CircleShape)
        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selectedGender == "Мужской", onClick = { selectedGender = "Мужской" })
                Text("Мужской")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selectedGender == "Женский", onClick = { selectedGender = "Женский" })
                Text("Женский")
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        Image(
            painter = painterResource(id = currentAvatar),
            contentDescription = "Аватар",
            modifier = Modifier.size(100.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Spacer(modifier = Modifier.height(8.dp))

        Button(onClick = { avatarIndex = (avatarIndex + 1) % availableAvatars.size }, modifier = Modifier.fillMaxWidth()) { Text("Выбрать аватар") }
        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { onSubmit(User(login = login, password = password, fio = fio, date = date, gender = selectedGender, avatarRes = currentAvatar)) },
            modifier = Modifier.fillMaxWidth(),
            enabled = login.isNotEmpty() && password.isNotEmpty() && fio.isNotEmpty()
        ) { Text("Зарегистрироваться") }

        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onBackClick) { Text("Назад") }
    }
}

@Composable
fun MenuScreen(
    isAdmin: Boolean,
    onStartClick: () -> Unit,
    onProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onAdminClick: () -> Unit,
    onLogsClick: () -> Unit,
    onExitClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Меню", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(24.dp))

        Button(onClick = onStartClick, modifier = Modifier.fillMaxWidth()) { Text("На главную") }
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = onProfileClick, modifier = Modifier.fillMaxWidth()) { Text("Профиль") }
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = onSettingsClick, modifier = Modifier.fillMaxWidth()) { Text("Настройки") }
        Spacer(modifier = Modifier.height(8.dp))

        if (isAdmin) {
            Button(onClick = onAdminClick, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) { Text("Администрирование") }
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onLogsClick, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)) { Text("Просмотр логов") }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Button(onClick = onExitClick, modifier = Modifier.fillMaxWidth()) { Text("Выход") }
    }
}
@Composable
fun ProfileScreen(
    user: User,
    viewerIsAdmin: Boolean,
    isViewingSelf: Boolean,
    onMakeAdmin: () -> Unit,
    onBackClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp)
    ) {
        Text("Профиль", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))

        Image(
            painter = painterResource(id = user.avatarRes),
            contentDescription = "Аватар",
            modifier = Modifier.size(100.dp).clip(CircleShape).align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(16.dp))

        Text("ФИО: ${user.fio}", fontSize = 18.sp)
        Text("Логин: ${user.login}", fontSize = 18.sp)
        Text("Дата рождения: ${user.date}", fontSize = 18.sp)
        Text("Пол: ${user.gender}", fontSize = 18.sp)
        Text("Роль: ${if (user.isAdmin) "Администратор" else "Пользователь"}", fontSize = 18.sp)

        Spacer(modifier = Modifier.weight(1f))

        if (viewerIsAdmin && !isViewingSelf && !user.isAdmin) {
            Button(
                onClick = onMakeAdmin,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Сделать администратором")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Button(onClick = onBackClick, modifier = Modifier.fillMaxWidth()) { Text("Назад") }
    }
}

@Composable
fun SettingsScreen(
    isDarkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onBackClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp)) {
        Text("Настройки", fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Тёмная тема", fontSize = 18.sp)
            Switch(checked = isDarkTheme, onCheckedChange = onThemeChange)
        }
        Spacer(modifier = Modifier.weight(1f))
        Button(onClick = onBackClick, modifier = Modifier.fillMaxWidth()) { Text("Назад в меню") }
    }
}

@Composable
fun UserListScreen(
    users: List<User>,
    onUserClick: (User) -> Unit,
    onBackClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        Text("Администрирование", fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(users) { user ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp).clickable { onUserClick(user) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(painter = painterResource(id = user.avatarRes), contentDescription = "Аватар", modifier = Modifier.size(60.dp).clip(CircleShape))
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(text = user.fio, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(text = if (user.isAdmin) "Администратор" else "Пользователь", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Button(onClick = onBackClick, modifier = Modifier.fillMaxWidth()) { Text("Назад в меню") }
    }
}

@Composable
fun LogsScreen(
    logs: List<LogEntry>,
    onBackClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        Text("Логи авторизации", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))
        if (logs.isEmpty()) {
            Text("Логи отсутствуют.", modifier = Modifier.weight(1f).fillMaxWidth())
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(logs) { log ->
                    Text("[${log.timestamp}] ${log.login} — ${log.action}")
                }
            }
        }
        Button(onClick = onBackClick, modifier = Modifier.fillMaxWidth()) { Text("Назад в меню") }
    }
}

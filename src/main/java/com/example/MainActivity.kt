package com.example.lab_5

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lab_5.ui.theme.Lab_5Theme
import kotlin.math.roundToInt

enum class Screen { WELCOME, REGISTRATION, MENU, PROFILE, SETTINGS, USER_LIST, LOGS, GAME }

class MainActivity : ComponentActivity() {

    private lateinit var repository: UserRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = AppDatabase.getInstance(applicationContext)
        // Весь доступ к БД из UI идёт через репозиторий, который работает в отдельных потоках
        repository = UserRepository(applicationContext, db.userDao())

        setContent {
            val context = LocalContext.current
            var isDarkTheme by remember { mutableStateOf(ThemePreferences.getTheme(context)) }

            Lab_5Theme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(
                        repository = repository,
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

    override fun onDestroy() {
        repository.release() // отменяем недоставленные сообщения из потоков БД
        LoginLogger.release() // и из потока логгера
        super.onDestroy()
    }
}

@Composable
fun AppNavigation(
    repository: UserRepository,
    isDarkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current

    var currentScreen by remember { mutableStateOf(Screen.WELCOME) }

    // currentUser - это тот, кто СЕЙЧАС вошел в систему (сессия)
    var currentUser by remember { mutableStateOf<User?>(null) }

    // viewingUser - это тот, чей профиль мы СМОТРИМ (если null, смотрим свой)
    var viewingUser by remember { mutableStateOf<User?>(null) }

    // Список пользователей загружается отдельным потоком при открытии экрана администрирования
    var allUsers by remember { mutableStateOf<List<User>>(emptyList()) }

    // true, пока выполняется запрос к БД в фоновом потоке (блокирует повторные нажатия)
    var isLoading by remember { mutableStateOf(false) }

    // Настройки имитации задержки БД
    var isDbDelayEnabled by remember { mutableStateOf(DbSettings.isDelayEnabled(context)) }
    var dbDelaySeconds by remember { mutableStateOf(DbSettings.getDelaySeconds(context)) }

    val navigateTo: (Screen) -> Unit = { currentScreen = it }

    // Текст логов: читается в потоке логгера, поэтому хранится в состоянии
    var logsText by remember { mutableStateOf("") }

    // Нажатие кнопки: запись «какой пользователь нажал какую кнопку» идёт в потоке логгера.
    // Пока никто не вошёл в систему, currentUser == null и в лог пишется «Гость».
    val logClick: (String) -> Unit = { button ->
        LoginLogger.logButtonClick(context, currentUser?.login, button)
    }

    // Общий обработчик ошибок БД (вызывается в UI thread)
    val onDbError: (Throwable) -> Unit = { e ->
        isLoading = false
        Toast.makeText(context, "Ошибка БД: ${e.message}", Toast.LENGTH_LONG).show()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (currentScreen) {
            Screen.WELCOME -> WelcomeScreen(
                onLoginClick = { login, pass ->
                    logClick("Войти")
                    if (!isLoading) {
                        isLoading = true
                        repository.authenticate(login, pass, onError = onDbError) { user ->
                            // Выполняется в UI thread после ответа из потока БД
                            isLoading = false
                            if (user != null) {
                                currentUser = user
                                viewingUser = null // Сбрасываем просмотр при новом входе
                                LoginLogger.logLogin(context, login)
                                navigateTo(Screen.MENU)
                            } else {
                                Toast.makeText(context, "Неверный логин или пароль", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                onRegisterClick = {
                    logClick("Регистрация")
                    navigateTo(Screen.REGISTRATION)
                },
                onExitClick = {
                    logClick("Выход")
                    onExitApp()
                }
            )

            Screen.REGISTRATION -> RegistrationScreen(
                context = context, // Передаем контекст для логирования
                onBackClick = {
                    logClick("Назад")
                    navigateTo(Screen.WELCOME)
                },
                onAvatarClick = { logClick("Выбрать аватар") },
                onTakePhotoClick = { logClick("Сделать фото") },
                onSubmit = { user: User ->
                    logClick("Зарегистрироваться")
                    if (!isLoading) {
                        isLoading = true
                        repository.registerUser(user, onError = onDbError) { savedUser ->
                            isLoading = false

                            //  ЛОГИРОВАНИЕ РЕГИСТРАЦИИ
                            LoginLogger.logRegistration(context, savedUser.login)

                            currentUser = savedUser
                            viewingUser = null
                            navigateTo(Screen.MENU)
                        }
                    }
                }
            )

            Screen.MENU -> MenuScreen(
                isAdmin = currentUser?.isAdmin ?: false,
                onStartClick = {
                    logClick("Старт")
                    navigateTo(Screen.GAME)
                },
                onProfileClick = {
                    logClick("Профиль")
                    viewingUser = null // Смотрим свой профиль
                    navigateTo(Screen.PROFILE)
                },
                onSettingsClick = {
                    logClick("Настройки")
                    navigateTo(Screen.SETTINGS)
                },
                onAdminClick = {
                    logClick("Администрирование")
                    if (!isLoading) {
                        isLoading = true
                        // Список пользователей запрашиваем в отдельном потоке,
                        // на экран администрирования переходим, когда данные пришли
                        repository.loadAllUsers(onError = onDbError) { users ->
                            allUsers = users
                            isLoading = false
                            navigateTo(Screen.USER_LIST)
                        }
                    }
                },
                onLogsClick = {
                    logClick("Просмотр логов")
                    // Логи читает поток логгера; экран открывается сразу, текст подставится, когда он ответит
                    logsText = "Загрузка логов…"
                    navigateTo(Screen.LOGS)
                    LoginLogger.readLogs(context) { logsText = it }
                },
                onExitClick = {
                    logClick("Выход") // до сброса currentUser
                    //  ВЫХОД В WELCOME SCREEN ВМЕСТО ЗАКРЫТИЯ ПРИЛОЖЕНИЯ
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
                        onTakePhotoClick = { logClick("Сделать фото") },
                        onPhotoTaken = { path ->
                            // Фото делается только для своего профиля (viewingUser == null)
                            if (!isLoading) {
                                isLoading = true
                                repository.updateAvatar(userToShow.id, path, onError = onDbError) {
                                    isLoading = false
                                    val updatedUser = userToShow.copy(avatarPath = path)
                                    currentUser = updatedUser
                                    allUsers = allUsers.map { if (it.id == updatedUser.id) updatedUser else it }
                                }
                            }
                        },
                        onMakeAdmin = {
                            logClick("Сделать администратором")
                            if (!isLoading) {
                                isLoading = true
                                repository.makeAdmin(userToShow.id, onError = onDbError) {
                                    isLoading = false
                                    val updatedUser = userToShow.copy(isAdmin = true)

                                    // Обновляем состояние в зависимости от того, чей профиль мы меняли
                                    if (viewingUser != null) {
                                        viewingUser = updatedUser
                                    } else {
                                        currentUser = updatedUser
                                    }
                                    // Flow больше нет, поэтому обновляем локальный список вручную
                                    allUsers = allUsers.map { if (it.id == updatedUser.id) updatedUser else it }

                                    Toast.makeText(context, "Пользователь теперь администратор", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onBackClick = {
                            logClick("Назад")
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
                isDbDelayEnabled = isDbDelayEnabled,
                onDbDelayEnabledChange = {
                    isDbDelayEnabled = it
                    DbSettings.setDelayEnabled(context, it)
                },
                dbDelaySeconds = dbDelaySeconds,
                onDbDelaySecondsChange = {
                    dbDelaySeconds = it
                    DbSettings.setDelaySeconds(context, it)
                },
                onBackClick = {
                    logClick("Назад в меню")
                    navigateTo(Screen.MENU)
                }
            )

            Screen.USER_LIST -> UserListScreen(
                users = allUsers,
                onUserClick = { selectedUser ->
                    viewingUser = selectedUser
                    navigateTo(Screen.PROFILE)
                },
                onBackClick = {
                    logClick("Назад в меню")
                    navigateTo(Screen.MENU)
                }
            )

            Screen.GAME -> GameScreen(
                onBackClick = {
                    logClick("Назад в меню (из игры)")
                    navigateTo(Screen.MENU)
                },
                onLog = { logClick(it) }
            )

            Screen.LOGS -> LogsScreen(
                logs = logsText,
                onBackClick = {
                    logClick("Назад в меню")
                    navigateTo(Screen.MENU)
                }
            )
        }

        // Пока работает поток БД - показываем индикатор и блокируем нажатия
        if (isLoading) {
            LoadingOverlay()
        }
    }
}

/** Затемнение с индикатором загрузки. Перехватывает все нажатия, пока идёт запрос к БД. */
@Composable
fun LoadingOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(12.dp))
            Text("Обращение к базе данных…", color = Color.White)
        }
    }
}

@Composable
fun RegistrationScreen(
    context: android.content.Context,
    onBackClick: () -> Unit,
    onAvatarClick: () -> Unit,
    onTakePhotoClick: () -> Unit,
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

    // Фото, снятое камерой (если null - используется аватар из списка)
    var photoPath by remember { mutableStateOf<String?>(null) }
    val openCamera = rememberCameraLauncher { path -> photoPath = path }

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

        AvatarImage(
            avatarRes = currentAvatar,
            avatarPath = photoPath,
            modifier = Modifier.size(100.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Spacer(modifier = Modifier.height(8.dp))

        Button(onClick = { onAvatarClick(); photoPath = null; avatarIndex = (avatarIndex + 1) % availableAvatars.size }, modifier = Modifier.fillMaxWidth()) { Text("Выбрать аватар") }
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = { onTakePhotoClick(); openCamera() }, modifier = Modifier.fillMaxWidth()) { Text("Сделать фото") }
        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { onSubmit(User(login = login, password = password, fio = fio, date = date, gender = selectedGender, avatarRes = currentAvatar, avatarPath = photoPath)) },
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

        Button(onClick = onStartClick, modifier = Modifier.fillMaxWidth()) { Text("Старт") }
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
    onTakePhotoClick: () -> Unit,
    onPhotoTaken: (String) -> Unit,
    onMakeAdmin: () -> Unit,
    onBackClick: () -> Unit
) {
    val openCamera = rememberCameraLauncher { path -> onPhotoTaken(path) }

    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp)
    ) {
        Text("Профиль", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))

        AvatarImage(
            avatarRes = user.avatarRes,
            avatarPath = user.avatarPath,
            modifier = Modifier.size(100.dp).clip(CircleShape).align(Alignment.CenterHorizontally)
        )
        if (isViewingSelf) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onTakePhotoClick(); openCamera() },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) { Text("Сделать фото") }
        }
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
    isDbDelayEnabled: Boolean,
    onDbDelayEnabledChange: (Boolean) -> Unit,
    dbDelaySeconds: Int,
    onDbDelaySecondsChange: (Int) -> Unit,
    onBackClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp)) {
        Text("Настройки", fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Тёмная тема", fontSize = 18.sp)
            Switch(checked = isDarkTheme, onCheckedChange = onThemeChange)
        }
        Spacer(modifier = Modifier.height(16.dp))

        // Имитация задержки при обращении к БД
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Имитация задержки БД", fontSize = 18.sp)
            Switch(checked = isDbDelayEnabled, onCheckedChange = onDbDelayEnabledChange)
        }
        if (isDbDelayEnabled) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("Задержка: $dbDelaySeconds с", fontSize = 16.sp)
            Slider(
                value = dbDelaySeconds.toFloat(),
                onValueChange = { onDbDelaySecondsChange(it.roundToInt()) },
                valueRange = DbSettings.MIN_DELAY_SECONDS.toFloat()..DbSettings.MAX_DELAY_SECONDS.toFloat(),
                steps = DbSettings.MAX_DELAY_SECONDS - DbSettings.MIN_DELAY_SECONDS - 1
            )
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
                    AvatarImage(avatarRes = user.avatarRes, avatarPath = user.avatarPath, modifier = Modifier.size(60.dp).clip(CircleShape))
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
    logs: String,
    onBackClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        Text("Логи авторизации", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = logs, modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).fillMaxWidth())
        Button(onClick = onBackClick, modifier = Modifier.fillMaxWidth()) { Text("Назад в меню") }
    }
}

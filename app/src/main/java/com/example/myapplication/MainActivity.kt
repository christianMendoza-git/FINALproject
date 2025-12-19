package com.example.myapplication

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.room.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "my-app-database")
            .fallbackToDestructiveMigration()
            .build()

        setContent {
            val navController = rememberNavController()
            val scope = rememberCoroutineScope()
            val context = LocalContext.current

            NavHost(navController = navController, startDestination = "welcome_screen") {

                composable("welcome_screen") {
                    WelcomeScreen(
                        onLoginClick = { navController.navigate("login_screen") },
                        onSignupClick = { navController.navigate("signup_screen") },
                        onSupportClick = { navController.navigate("support_screen") }
                    )
                }

                composable("signup_screen") {
                    SignupScreen(
                        onSaveUser = { user, email ->
                            scope.launch {
                                val newId = db.userDao().insertUser(User(username = user, email = email, balance = 100.00))
                                navController.navigate("main_hub/$newId/true") { popUpTo("welcome_screen") { inclusive = true } }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable("login_screen") {
                    LoginScreen(
                        onLoginAttempt = { user, email ->
                            scope.launch {
                                val foundUser = db.userDao().login(user, email)
                                if (foundUser != null) {
                                    navController.navigate("main_hub/${foundUser.id}/false") { popUpTo("welcome_screen") { inclusive = true } }
                                } else {
                                    Toast.makeText(context, "User not found!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable("support_screen") {
                    SupportScreen(
                        onBack = { navController.popBackStack() },
                        onSubmit = { message ->
                            scope.launch {
                                db.userDao().insertTicket(Ticket(message = message))
                                Toast.makeText(context, "Ticket Sent!", Toast.LENGTH_LONG).show()
                                navController.popBackStack()
                            }
                        }
                    )
                }

                composable(
                    route = "main_hub/{userId}/{isNewUser}",
                    arguments = listOf(navArgument("userId") { type = NavType.IntType }, navArgument("isNewUser") { type = NavType.BoolType })
                ) { backStackEntry ->
                    val userId = backStackEntry.arguments?.getInt("userId") ?: 0
                    val isNewUser = backStackEntry.arguments?.getBoolean("isNewUser") ?: false

                    val userState = db.userDao().getUser(userId).collectAsState(initial = null)
                    val currentUser = userState.value

                    if (currentUser != null) {
                        MainHubScreen(
                            user = currentUser,
                            isNewUser = isNewUser,
                            db = db,
                            onLogout = { navController.navigate("welcome_screen") { popUpTo(0) } }
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                }
            }
        }
    }
}

val ScreenBackground  = Color(0xFFD3D3D3)
val TextColor = Color.Black
val ButtonBlack = Color(0xFF000000)
val BottomBlue = Color(0xFF0000FF)
val ButtonGrey = Color(0xFFD3D3D3)
val BorderRed = Color(0xFFFF0000)
val BorderWhite = Color(0xFF000000)

@Composable
fun MainHubScreen(user: User, isNewUser: Boolean, db: AppDatabase, onLogout: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { 5 })
    val scope = rememberCoroutineScope()
    var showBonusDialog by remember { mutableStateOf(isNewUser) }

    if (showBonusDialog) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Welcome Bonus!") },
            text = { Text("You got start funds!") },
            confirmButton = { Button(onClick = { showBonusDialog = false }) { Text("OK") } }
        )
    }

    Scaffold(
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().height(50.dp).background(Color.Black),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(5) { iteration ->
                    val color = if (pagerState.currentPage == iteration) Color.White else Color.Gray
                    Box(modifier = Modifier.padding(4.dp).clip(CircleShape).background(color).size(12.dp))
                }
            }
        }
    ) { padding ->
        HorizontalPager(state = pagerState, modifier = Modifier.padding(padding)) { page ->
            when (page) {
                0 -> DashboardPage(
                    user = user,
                    onBuyTokens = { count, cost -> scope.launch { db.userDao().updateUser(user.copy(balance = user.balance - cost, tokenBalance = user.tokenBalance + count)) } },
                    onLogout = onLogout
                )
                1 -> CoinFlipPage(
                    user = user,
                    onGameEnd = { isWin ->
                        scope.launch {
                            var updatedUser = user.copy(tokenBalance = user.tokenBalance - 1)
                            if (isWin) updatedUser = updatedUser.copy(tokenBalance = updatedUser.tokenBalance + 2)
                            db.userDao().updateUser(updatedUser)
                        }
                    }
                )
                2 -> HorseRacingPage(
                    user = user,
                    onGameEnd = { isWin ->
                        scope.launch {
                            var updatedUser = user.copy(tokenBalance = user.tokenBalance - 1)
                            if (isWin) updatedUser = updatedUser.copy(tokenBalance = updatedUser.tokenBalance + 3)
                            db.userDao().updateUser(updatedUser)
                        }
                    }
                )
                3 -> BlackjackPage(
                    user = user,
                    onGameEnd = { winAmount ->
                        scope.launch {
                            if (winAmount > 0) {
                                db.userDao().updateUser(user.copy(tokenBalance = user.tokenBalance + winAmount))
                            }
                        }
                    },
                    onDeductCost = {
                        scope.launch {
                            db.userDao().updateUser(user.copy(tokenBalance = user.tokenBalance - 1))
                        }
                    }
                )
                4 -> ChallengePage(
                    user = user,
                    onDeductEntry = {
                        scope.launch {
                            db.userDao().updateUser(user.copy(tokenBalance = user.tokenBalance - 5))
                        }
                    },
                    onChallengeComplete = {
                        scope.launch {
                            db.userDao().updateUser(user.copy(tokenBalance = user.tokenBalance + 12))
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun ChallengePage(user: User, onDeductEntry: () -> Unit, onChallengeComplete: () -> Unit) {
    var stage by remember { mutableStateOf(0) }
    var statusText by remember { mutableStateOf("Dare to play?") }

    Column(
        Modifier.fillMaxSize().background(ScreenBackground).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("THE GAUNTLET", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.Red)
        Spacer(Modifier.height(10.dp))
        Text("Cost: 5 Tokens | Reward: 12 Tokens", color = TextColor, fontSize = 18.sp)
        Spacer(Modifier.height(40.dp))

        Box(
            Modifier.fillMaxWidth().height(200.dp).border(4.dp, Color.Black, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(statusText, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextColor,  textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                if (stage in 1..3) {
                    Spacer(Modifier.height(20.dp))
                    Text("Round $stage/3", color = Color.Gray)
                }
            }
        }

        Spacer(Modifier.height(40.dp))

        if (stage == 0) {
            Button(
                onClick = {
                    if (user.tokenBalance >= 5) {
                        onDeductEntry()
                        stage = 1
                        statusText = "Round 1: Coin Flip\nHeads or Tails?"
                    }
                },
                enabled = user.tokenBalance >= 5,
                colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack),
                modifier = Modifier.fillMaxWidth().height(60.dp)
            ) {
                Text("START CHALLENGE (5 Tokens)", color = Color.White)
            }
            if (user.tokenBalance < 5) Text("Not enough tokens", color = Color.Red, modifier = Modifier.padding(top=8.dp))
        }

        if (stage == 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Button(onClick = { if (Random.nextBoolean()) { stage = 2; statusText = "Round 2: Dice Roll\nEven or Odd?" } else { stage = 5; statusText = "You Lost on Round 1!" } }, colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack)) { Text("HEADS") }
                Button(onClick = { if (Random.nextBoolean()) { stage = 2; statusText = "Round 2: Dice Roll\nEven or Odd?" } else { stage = 5; statusText = "You Lost on Round 1!" } }, colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack)) { Text("TAILS") }
            }
        }

        if (stage == 2) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Button(onClick = { if (Random.nextBoolean()) { stage = 3; statusText = "Final Round: Cards\nRed or Black?" } else { stage = 5; statusText = "You Lost on Round 2!" } }, colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack)) { Text("EVEN") }
                Button(onClick = { if (Random.nextBoolean()) { stage = 3; statusText = "Final Round: Cards\nRed or Black?" } else { stage = 5; statusText = "You Lost on Round 2!" } }, colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack)) { Text("ODD") }
            }
        }

        if (stage == 3) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Button(onClick = {
                    if (Random.nextBoolean()) {
                        stage = 4
                        statusText = "CHAMPION!\nYou won 12 Tokens!"
                        onChallengeComplete()
                    } else {
                        stage = 5
                        statusText = "You Lost on the Final Round!"
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = Color.Red)) { Text("RED") }

                Button(onClick = {
                    if (Random.nextBoolean()) {
                        stage = 4
                        statusText = "CHAMPION!\nYou won 12 Tokens!"
                        onChallengeComplete()
                    } else {
                        stage = 5
                        statusText = "You Lost on the Final Round!"
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = Color.Black)) { Text("BLACK") }
            }
        }

        if (stage == 4 || stage == 5) {
            Button(
                onClick = { stage = 0; statusText = "Dare to play again?" },
                colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack),
                modifier = Modifier.padding(top = 20.dp)
            ) {
                Text(if (stage == 4) "Collect & Reset" else "Try Again", color = Color.White)
            }
        }
    }
}

@Composable
fun DashboardPage(user: User, onBuyTokens: (Int, Double) -> Unit, onLogout: () -> Unit) {
    var sliderValue by remember { mutableFloatStateOf(1f) }
    val tokenCount = sliderValue.toInt()
    val totalCost = tokenCount * 3.0
    val context = LocalContext.current

    Column(Modifier.fillMaxSize().background(ScreenBackground)) {
        Box(Modifier.fillMaxWidth().height(150.dp).background(Color.Black)) {
            TextButton(onClick = onLogout, modifier = Modifier.align(Alignment.TopEnd)) { Text("Logout", color = Color.Red) }
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("balance", color = Color.White)
                Text("$${String.format("%.2f", user.balance)}", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text("tokens: ${user.tokenBalance} / 25", color = Color.White, fontSize = 20.sp)
            }
        }
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {

            Spacer(Modifier.height(20.dp))
            Divider()
            Text("Buy Tokens ($3.00/each)", color = TextColor)
            Slider(value = sliderValue, onValueChange = { sliderValue = it }, valueRange = 1f..10f, steps = 9)
            Text("Cost: $${String.format("%.2f", totalCost)}", color = TextColor)

            Button(
                onClick = {
                    if (user.tokenBalance + tokenCount > 25) {
                        Toast.makeText(context, "You cannot hold more than 25 tokens!", Toast.LENGTH_SHORT).show()
                    } else {
                        onBuyTokens(tokenCount, totalCost)
                    }
                },
                enabled = user.balance >= totalCost,
                colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Purchase", color = Color.White)
            }

            if (user.tokenBalance >= 25) {
                Text("Token Limit Reached", color = Color.Red, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun BlackjackPage(user: User, onGameEnd: (Int) -> Unit, onDeductCost: () -> Unit) {
    var gameState by remember { mutableStateOf("START") }
    var playerHand by remember { mutableStateOf(listOf<Int>()) }
    var dealerHand by remember { mutableStateOf(listOf<Int>()) }
    var resultMessage by remember { mutableStateOf("") }

    fun calculateScore(hand: List<Int>): Int {
        var score = 0; var aces = 0
        for (card in hand) {
            if (card == 1) aces++ else if (card >= 10) score += 10 else score += card
        }
        for (i in 0 until aces) score += 11
        while (score > 21 && aces > 0) { score -= 10; aces-- }
        return score
    }

    fun drawCard(): Int { return Random.nextInt(1, 14) }

    Column(Modifier.fillMaxSize().background(ScreenBackground).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Blackjack", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TextColor)
        Text("Cost: 1 Token | Win: 2 Tokens", color = TextColor)
        Spacer(Modifier.height(30.dp))

        if (gameState == "START") {
            Button(
                onClick = {
                    if (user.tokenBalance >= 1) {
                        onDeductCost()
                        playerHand = listOf(drawCard(), drawCard())
                        dealerHand = listOf(drawCard(), drawCard())
                        gameState = "PLAYING"
                        resultMessage = ""
                        if (calculateScore(playerHand) == 21) {
                            gameState = "END"
                            if (calculateScore(dealerHand) == 21) {
                                resultMessage = "Push!"
                                onGameEnd(1)
                            } else {
                                resultMessage = "Blackjack! You Win!"
                                onGameEnd(2)
                            }
                        }
                    }
                },
                enabled = user.tokenBalance >= 1,
                colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack)
            ) { Text("Deal (1 Token)", color = Color.White) }
            if (user.tokenBalance < 1) Text("Not enough tokens", color = Color.Red)
        } else {
            Text("Dealer", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                dealerHand.forEachIndexed { index, card ->
                    val display = if (index == 1 && gameState == "PLAYING") "?" else if (card == 1) "A" else if (card >= 11) listOf("J","Q","K")[card-11] else card.toString()
                    CardBox(display)
                }
            }
            if (gameState == "END") Text("Score: ${calculateScore(dealerHand)}", color = TextColor)
            Spacer(Modifier.height(30.dp))
            Text("You", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                playerHand.forEach { card ->
                    val display = if (card == 1) "A" else if (card >= 11) listOf("J","Q","K")[card-11] else card.toString()
                    CardBox(display)
                }
            }
            Text("Score: ${calculateScore(playerHand)}", color = TextColor)
            Spacer(Modifier.height(30.dp))

            if (gameState == "PLAYING") {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Button(onClick = {
                        val newHand = playerHand.toMutableList(); newHand.add(drawCard()); playerHand = newHand
                        if (calculateScore(playerHand) > 21) { gameState = "END"; resultMessage = "Bust! You Lose."; onGameEnd(0) }
                    }, colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack)) { Text("Hit") }

                    Button(onClick = {
                        gameState = "END"
                        var dHand = dealerHand.toMutableList()
                        while (calculateScore(dHand) < 17) dHand.add(drawCard())
                        dealerHand = dHand
                        val pScore = calculateScore(playerHand); val dScore = calculateScore(dealerHand)
                        if (dScore > 21 || pScore > dScore) { resultMessage = "You Win!"; onGameEnd(2) }
                        else if (dScore == pScore) { resultMessage = "Push!"; onGameEnd(1) }
                        else { resultMessage = "Dealer Wins."; onGameEnd(0) }
                    }, colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack)) { Text("Stand") }
                }
            } else {
                Text(resultMessage, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = if(resultMessage.contains("Win")) Color.Green else Color.Red)
                Button(onClick = { gameState = "START" }, colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack)) { Text("Play Again") }
            }
        }
    }
}

@Composable
fun CardBox(text: String) {
    Box(modifier = Modifier.size(50.dp, 70.dp).background(Color.White).border(2.dp, Color.Black, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
        Text(text, fontWeight = FontWeight.Bold, color = Color.Black)
    }
}

@Composable
fun CoinFlipPage(user: User, onGameEnd: (Boolean) -> Unit) {
    var coinState by remember { mutableStateOf("START") }
    var lastWin by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(ScreenBackground), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("Coin Flip", fontSize = 40.sp, color = TextColor, fontWeight = FontWeight.Bold)
        Text("Cost: 1 Token | Win: 2 Tokens", color = TextColor)
        Spacer(Modifier.height(30.dp))

        Box(modifier = Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            when (coinState) {
                "FLIPPING" -> Box(Modifier.size(200.dp).clip(CircleShape).background(Color.Gray).border(5.dp, Color.Black, CircleShape), contentAlignment = Alignment.Center) { Text("?", fontSize = 80.sp, color = Color.White) }
                "HEADS" -> Image(painter = painterResource(id = R.drawable.heads), contentDescription = null, modifier = Modifier.fillMaxSize())
                "TAILS" -> Image(painter = painterResource(id = R.drawable.tails), contentDescription = null, modifier = Modifier.fillMaxSize())
                else -> Image(painter = painterResource(id = R.drawable.heads), contentDescription = null, modifier = Modifier.fillMaxSize())
            }
        }

        Spacer(Modifier.height(30.dp))
        if (coinState == "HEADS" || coinState == "TAILS") {
            Text(text = if (lastWin) "YOU WON!" else "YOU LOST!", fontSize = 30.sp, color = if (lastWin) Color.Green else Color.Red, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(30.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Button(
                onClick = {
                    if (user.tokenBalance >= 1) {
                        coinState = "FLIPPING"
                        scope.launch {
                            delay(1000)
                            val result = if (Random.nextBoolean()) "HEADS" else "TAILS"
                            coinState = result
                            val isWin = (result == "HEADS")
                            lastWin = isWin
                            onGameEnd(isWin)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack), enabled = user.tokenBalance >= 1 && coinState != "FLIPPING"
            ) { Text("Bet HEADS", color = Color.White) }

            Button(
                onClick = {
                    if (user.tokenBalance >= 1) {
                        coinState = "FLIPPING"
                        scope.launch {
                            delay(1000)
                            val result = if (Random.nextBoolean()) "HEADS" else "TAILS"
                            coinState = result
                            val isWin = (result == "TAILS")
                            lastWin = isWin
                            onGameEnd(isWin)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack), enabled = user.tokenBalance >= 1 && coinState != "FLIPPING"
            ) { Text("Bet TAILS", color = Color.White) }
        }
    }
}

@Composable
fun SupportScreen(onBack: () -> Unit, onSubmit: (String) -> Unit) {
    var message by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(ScreenBackground)) {
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(16.dp)) { Text("Back", color = TextColor) }
        Column(modifier = Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Support Ticket", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TextColor)
            Text("Describe your issue below:", color = TextColor)
            OutlinedTextField(
                value = message, onValueChange = { message = it }, label = { Text("Message") },
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White, focusedTextColor = Color.Black),
                modifier = Modifier.fillMaxWidth().height(150.dp), maxLines = 5
            )
            Button(onClick = { if (message.isNotBlank()) onSubmit(message) }, colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack), modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Send Ticket", color = Color.White) }
        }
    }
}

@Composable
fun WelcomeScreen(onLoginClick: () -> Unit, onSignupClick: () -> Unit, onSupportClick: () -> Unit) {
    var showRulesDialog by remember { mutableStateOf(false) }
    var showHotlineDialog by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(ScreenBackground)) {
        Box(modifier = Modifier.padding(16.dp).align(Alignment.TopStart).clip(RoundedCornerShape(20.dp)).background(ButtonBlack).clickable { showRulesDialog = true }.padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text("TOS", color = Color.White, fontSize = 12.sp)
        }

        Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(30.dp)) {
            CenterButton(text = "Login", borderColor = BorderRed, onClick = onLoginClick)
            CenterButton(text = "signup", borderColor = BorderWhite.copy(alpha = 0.5f), onClick = onSignupClick)
            CenterButton(text = "support", borderColor = null, onClick = onSupportClick)
        }

        Box(modifier = Modifier.fillMaxWidth().height(100.dp).background(BottomBlue).align(Alignment.BottomCenter).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
            Text("sign up now for  A free 10 dollar \ndeposit or betting slip", color = Color.White, fontSize = 20.sp, lineHeight = 24.sp)
        }

        if (showRulesDialog) {
            AlertDialog(
                onDismissRequest = { showRulesDialog = false },
                title = { Text("House Rules") },
                text = { Text("Standard fair play rules apply.") },
                confirmButton = { Button(onClick = { showRulesDialog = false; showHotlineDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack)) { Text("I Understand", color = Color.White) } }
            )
        }

        if (showHotlineDialog) {
            AlertDialog(
                onDismissRequest = { showHotlineDialog = false },
                title = { Text("Play Responsibly") },
                text = { Text("Hotline: 1-800-522-4700") },
                confirmButton = { Button(onClick = { showHotlineDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack)) { Text("Close", color = Color.White) } }
            )
        }
    }
}

@Composable
fun CenterButton(text: String, borderColor: Color?, onClick: () -> Unit) {
    var modifier = Modifier.width(200.dp).height(70.dp).clip(RoundedCornerShape(35.dp)).background(ButtonBlack).clickable { onClick() }
    if (borderColor != null) modifier = modifier.border(width = if (text == "Login") 2.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(35.dp))
    Box(modifier = modifier, contentAlignment = Alignment.Center) { Text(text = text, color = Color.White, fontSize = 22.sp) }
}

@Composable
fun SignupScreen(onSaveUser: (String, String) -> Unit, onBack: () -> Unit) {
    var u by remember { mutableStateOf("") }; var e by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(ScreenBackground).padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        OutlinedTextField(value = u, onValueChange = { u = it }, label = { Text("User") }); Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = e, onValueChange = { e = it }, label = { Text("Email") }); Spacer(Modifier.height(10.dp))
        Button(onClick = { onSaveUser(u, e) }) { Text("Create") }
        TextButton(onClick = onBack) { Text("Back", color = TextColor) }
    }
}

@Composable
fun LoginScreen(onLoginAttempt: (String, String) -> Unit, onBack: () -> Unit) {
    var u by remember { mutableStateOf("") }; var p by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(ScreenBackground).padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        OutlinedTextField(value = u, onValueChange = { u = it }, label = { Text("User") }, singleLine = true); Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = p, onValueChange = { p = it }, label = { Text("Password") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrect = false)); Spacer(Modifier.height(10.dp))
        Button(onClick = { onLoginAttempt(u, p) }) { Text("Login") }
        TextButton(onClick = onBack) { Text("Back", color = TextColor) }
    }
}

@Composable
fun HorseRacingPage(user: User, onGameEnd: (Boolean) -> Unit) {
    val horseImages = listOf(
        R.drawable.calendar_icon,
        R.drawable.fnaf_plush,
        R.drawable.valorant_skin,
        R.drawable.pikachu_plush
    )
    val horseNames = listOf("Calendar", "FNAF", "Valorant", "Pikachu")
    val progressColors = listOf(Color.Red, Color(0xFFFFA500), Color(0xFF800080), Color.Yellow)

    var selectedHorse by remember { mutableIntStateOf(-1) }
    var isRacing by remember { mutableStateOf(false) }
    var winner by remember { mutableIntStateOf(-1) }
    val progress = remember { mutableStateListOf(0f, 0f, 0f, 0f) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(ScreenBackground).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Horse Racing", fontSize = 32.sp, color = TextColor, fontWeight = FontWeight.Bold)
        Text("Cost: 1 Token | Win: 3 Tokens", color = TextColor)
        Spacer(Modifier.height(20.dp))

        Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.1f)).padding(8.dp).border(2.dp, Color.Black)) {
            horseNames.forEachIndexed { index, name ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                    Box(Modifier.weight(0.15f).aspectRatio(1f).clip(CircleShape).border(2.dp, if (selectedHorse == index) Color.Green else Color.Transparent, CircleShape)) {
                        Image(
                            painter = painterResource(id = horseImages[index]),
                            contentDescription = name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    LinearProgressIndicator(progress = { progress[index] }, modifier = Modifier.weight(0.85f).height(20.dp).padding(start = 8.dp), color = progressColors[index], trackColor = Color.LightGray)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        if (winner != -1) {
            Text(text = if (winner == selectedHorse) "YOU WON!" else "${horseNames[winner]} WON!", fontSize = 28.sp, color = if (winner == selectedHorse) Color.Green else Color.Red, fontWeight = FontWeight.Bold)
        } else if (selectedHorse != -1) {
            Text("Selected: ${horseNames[selectedHorse]}", color = TextColor, fontSize = 18.sp)
        } else {
            Text("Select a horse to start!", color = TextColor)
        }
        Spacer(Modifier.weight(1f))
        if (!isRacing) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                horseImages.forEachIndexed { index, imageRes ->
                    Button(
                        onClick = { selectedHorse = index },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        modifier = Modifier.size(60.dp).clip(CircleShape).border(3.dp, if (selectedHorse == index) Color.Green else Color.Transparent, CircleShape),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Image(
                            painter = painterResource(id = imageRes),
                            contentDescription = horseNames[index],
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    if (user.tokenBalance >= 1 && selectedHorse != -1) {
                        isRacing = true; winner = -1; for(i in 0..3) progress[i] = 0f
                        scope.launch {
                            while (progress.all { it < 1.0f }) {
                                delay(50)
                                for (i in 0..3) {
                                    if (progress[i] < 1.0f) progress[i] += (Random.nextFloat() * 0.04f) + 0.01f
                                    if (progress[i] >= 1.0f && winner == -1) { winner = i; break }
                                }
                                if (winner != -1) break
                            }
                            isRacing = false; onGameEnd(selectedHorse == winner)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp), enabled = selectedHorse != -1 && user.tokenBalance >= 1, colors = ButtonDefaults.buttonColors(containerColor = ButtonBlack)
            ) { Text(if (user.tokenBalance < 1) "Need Tokens" else "START RACE (1 Token)", color = Color.White) }
        } else {
            Text("RACING...", color = TextColor, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}


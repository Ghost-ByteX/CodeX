package com.codex.offlineide.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun OfflineDocsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Offline Help & Documentation",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("English Guide") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("বাংলা গাইড (Bengali)") })
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 800.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (selectedTab == 0) {
                    item {
                        DocCard(
                            title = "1. Python 3.11 Offline Runtime",
                            body = "Powered by an embedded CPython 3.11 interpreter (Chaquopy). Supports standard library modules (math, json, datetime, os, random, etc.), multi-file local imports inside your project folder, interactive input() via the Console input bar, full tracebacks, and safe Stop interruption.",
                        )
                    }
                    item {
                        DocCard(
                            title = "2. Java 8 Offline Compiler & Execution",
                            body = "Compiles .java files in your project with Java 8 source compatibility using the bundled Janino compiler against core Java APIs (no javax.lang.model dependency), converts .class bytecode to Dalvik .dex locally, and executes Main(String[] args) inside Android ART via InMemoryDexClassLoader. Includes an in-app Java fallback interpreter and supports multi-class packages and interactive Scanner(System.in).",
                        )
                    }
                    item {
                        DocCard(
                            title = "3. HTML, CSS & JS Offline WebView",
                            body = "Renders local .html, .css, .js, and local image/SVG assets strictly inside your project sandbox with zero internet access. Supports relative paths, multi-page HTML navigation, Split Editor/Preview, Live auto-reload, and Full-Screen Preview.",
                        )
                    }
                    item {
                        DocCard(
                            title = "4. Privacy, Security & Unsupported System Ops",
                            body = "All code stays 100% on your device. No account, no cloud API, and no code upload. File operations are sandboxed to your project directory. OS-level operations such as spawning native desktop subprocesses (e.g., os.system('bash') or ProcessBuilder desktop binaries) or accessing external restricted directories are blocked for Android security.",
                        )
                    }
                } else {
                    item {
                        DocCard(
                            title = "১. নতুন প্রজেক্ট তৈরি ও পরিচালনা",
                            body = "হোম ড্যাশবোর্ড থেকে Java, Python, HTML অথবা CSS কার্ডে ট্যাপ করুন এবং টেমপ্লেট বেছে নিন। এক্সপ্লোরার ড্রয়ার থেকে নতুন ফাইল, ফোল্ডার, রিনেম, কপি, মুভ, ডুপ্লিকেট ও ZIP এক্সপোর্ট করতে পারবেন।",
                        )
                    }
                    item {
                        DocCard(
                            title = "২. অফলাইন Python ও Java চালানো",
                            body = "উপরের Run (▶) বাটনে ট্যাপ করলেই ইন্টারনেট ছাড়াই প্রোগ্রাম রান হবে। Python-এর input() বা Java-এর Scanner(System.in) ব্যবহার করলে নিচের কনসোল ইনপুট বক্সে লিখে Send চাপুন। Stop (■) বাটনে ট্যাপ করে চলমান প্রোগ্রাম থামানো যাবে।",
                        )
                    }
                    item {
                        DocCard(
                            title = "৩. HTML ও CSS লাইভ প্রিভিউ",
                            body = "HTML/CSS প্রজেক্টে কোড লিখলেই অটো-সেভ হয়ে অফলাইন WebView-তে প্রিভিউ দেখাবে। Split বাটন দিয়ে কোড ও প্রিভিউ পাশাপাশি দেখা যায় এবং Fullscreen বাটনে পূর্ণ স্ক্রিনে দেখা যায়।",
                        )
                    }
                    item {
                        DocCard(
                            title = "৪. ব্যাকআপ ও রিস্টোর",
                            body = "Settings > Backup ZIP ব্যবহার করে আপনার সব প্রজেক্ট একটি ZIP ফাইলে সংরক্ষণ করতে এবং পরে Restore বাটন দিয়ে পুনরায় ফিরিয়ে আনতে পারবেন।",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DocCard(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(16.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

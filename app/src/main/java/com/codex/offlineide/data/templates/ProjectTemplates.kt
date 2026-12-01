package com.codex.offlineide.data.templates

import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.data.model.ProjectTemplate

object ProjectTemplates {

    val allTemplates: List<ProjectTemplate> = listOf(
        // ==================== PYTHON ====================
        ProjectTemplate(
            id = "py_hello",
            language = ProjectLanguage.PYTHON,
            title = "Hello World",
            subtitle = "Minimal Python 3 script ready to run offline",
            entryFile = "main.py",
            files = mapOf(
                "main.py" to """
                    print("Hello from CodeX")
                    print("Python 3 offline runtime is ready!")
                """.trimIndent() + "\n",
            ),
        ),
        ProjectTemplate(
            id = "py_calculator",
            language = ProjectLanguage.PYTHON,
            title = "Calculator",
            subtitle = "Multi-file interactive CLI calculator using input()",
            entryFile = "main.py",
            files = mapOf(
                "main.py" to """
                    from operations import calculate

                    print("=== CodeX Offline Python Calculator ===")
                    try:
                        a = float(input("Enter first number: "))
                        op = input("Enter operator (+, -, *, /): ").strip()
                        b = float(input("Enter second number: "))
                        result = calculate(a, b, op)
                        print(f"Result: {a} {op} {b} = {result}")
                    except ValueError as err:
                        print(f"Input error: {err}")
                    except ZeroDivisionError as err:
                        print(f"Math error: {err}")
                """.trimIndent() + "\n",
                "operations.py" to """
                    def calculate(a: float, b: float, op: str) -> float:
                        if op == "+":
                            return a + b
                        if op == "-":
                            return a - b
                        if op == "*":
                            return a * b
                        if op == "/":
                            if b == 0:
                                raise ZeroDivisionError("Cannot divide by zero")
                            return a / b
                        raise ValueError(f"Unsupported operator: {op}")
                """.trimIndent() + "\n",
            ),
        ),
        ProjectTemplate(
            id = "py_basic_app",
            language = ProjectLanguage.PYTHON,
            title = "Basic Application",
            subtitle = "Structured multi-folder task tracker with JSON storage",
            entryFile = "main.py",
            files = mapOf(
                "main.py" to """
                    from models.task import Task
                    import storage

                    def main():
                        tasks = storage.load_tasks()
                        if not tasks:
                            tasks = [
                                Task(title="Build offline Python app", done=True),
                                Task(title="Explore CodeX terminal", done=False),
                            ]
                            storage.save_tasks(tasks)

                        print("CodeX Task Manager (Offline)")
                        for idx, task in enumerate(tasks, start=1):
                            mark = "x" if task.done else " "
                            print(f"{idx}. [{mark}] {task.title}")

                    if __name__ == "__main__":
                        main()
                """.trimIndent() + "\n",
                "models/__init__.py" to "",
                "models/task.py" to """
                    from dataclasses import dataclass, asdict

                    @dataclass
                    class Task:
                        title: str
                        done: bool = False

                        def to_dict(self):
                            return asdict(self)
                """.trimIndent() + "\n",
                "storage.py" to """
                    import json
                    import os
                    from models.task import Task

                    DATA_FILE = "tasks.json"

                    def load_tasks():
                        if not os.path.exists(DATA_FILE):
                            return []
                        with open(DATA_FILE, "r", encoding="utf-8") as f:
                            raw = json.load(f)
                        return [Task(**item) for item in raw]

                    def save_tasks(tasks):
                        with open(DATA_FILE, "w", encoding="utf-8") as f:
                            json.dump([t.to_dict() for t in tasks], f, indent=2)
                """.trimIndent() + "\n",
                "README.md" to "# Basic Python Application\n\nRun `main.py` to execute the offline task manager.\n",
            ),
        ),

        // ==================== JAVA ====================
        ProjectTemplate(
            id = "java_hello",
            language = ProjectLanguage.JAVA,
            title = "Hello World",
            subtitle = "Classic Main class compiled and executed offline",
            entryFile = "Main.java",
            files = mapOf(
                "Main.java" to """
                    public class Main {
                        public static void main(String[] args) {
                            System.out.println("Hello from CodeX");
                        }
                    }
                """.trimIndent() + "\n",
            ),
        ),
        ProjectTemplate(
            id = "java_calculator",
            language = ProjectLanguage.JAVA,
            title = "Calculator",
            subtitle = "Interactive Scanner calculator with separate helper class",
            entryFile = "Main.java",
            files = mapOf(
                "Main.java" to """
                    import java.util.Scanner;

                    public class Main {
                        public static void main(String[] args) {
                            Scanner scanner = new Scanner(System.in);
                            System.out.println("=== CodeX Java Calculator ===");
                            System.out.print("Enter first number: ");
                            double a = scanner.nextDouble();
                            System.out.print("Enter operator (+, -, *, /): ");
                            String op = scanner.next();
                            System.out.print("Enter second number: ");
                            double b = scanner.nextDouble();

                            double result = CalculatorEngine.compute(a, b, op);
                            System.out.println("Result = " + result);
                        }
                    }
                """.trimIndent() + "\n",
                "CalculatorEngine.java" to """
                    public class CalculatorEngine {
                        public static double compute(double a, double b, String op) {
                            if ("+".equals(op)) return a + b;
                            if ("-".equals(op)) return a - b;
                            if ("*".equals(op)) return a * b;
                            if ("/".equals(op)) {
                                if (b == 0) {
                                    throw new IllegalArgumentException("Division by zero");
                                }
                                return a / b;
                            }
                            throw new IllegalArgumentException("Unknown operator: " + op);
                        }
                    }
                """.trimIndent() + "\n",
            ),
        ),
        ProjectTemplate(
            id = "java_class_project",
            language = ProjectLanguage.JAVA,
            title = "Basic Class Project",
            subtitle = "Multi-package OOP project with models and services",
            entryFile = "src/Main.java",
            files = mapOf(
                "src/Main.java" to """
                    import model.Student;
                    import service.GradeBook;

                    public class Main {
                        public static void main(String[] args) {
                            GradeBook book = new GradeBook();
                            book.addStudent(new Student("Amina", 94));
                            book.addStudent(new Student("Tariq", 88));
                            book.addStudent(new Student("Rafi", 91));
                            book.printSummary();
                        }
                    }
                """.trimIndent() + "\n",
                "src/model/Student.java" to """
                    package model;

                    public class Student {
                        private final String name;
                        private final int score;

                        public Student(String name, int score) {
                            this.name = name;
                            this.score = score;
                        }

                        public String getName() {
                            return name;
                        }

                        public int getScore() {
                            return score;
                        }
                    }
                """.trimIndent() + "\n",
                "src/service/GradeBook.java" to """
                    package service;

                    import java.util.ArrayList;
                    import java.util.List;
                    import model.Student;

                    public class GradeBook {
                        private final List<Student> students = new ArrayList<Student>();

                        public void addStudent(Student student) {
                            students.add(student);
                        }

                        public void printSummary() {
                            int total = 0;
                            System.out.println("=== Class Roster ===");
                            for (int i = 0; i < students.size(); i++) {
                                Student s = (Student) students.get(i);
                                total += s.getScore();
                                System.out.println((i + 1) + ". " + s.getName() + " -> " + s.getScore());
                            }
                            double avg = students.isEmpty() ? 0.0 : (double) total / students.size();
                            System.out.println("Average Score: " + avg);
                        }
                    }
                """.trimIndent() + "\n",
            ),
        ),

        // ==================== HTML / CSS ====================
        ProjectTemplate(
            id = "html_blank",
            language = ProjectLanguage.HTML,
            title = "Blank Website",
            subtitle = "Clean HTML5 + CSS3 + JS starter with live preview",
            entryFile = "index.html",
            files = mapOf(
                "index.html" to """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                      <meta charset="UTF-8" />
                      <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                      <title>CodeX Web Starter</title>
                      <link rel="stylesheet" href="styles.css" />
                    </head>
                    <body>
                      <main class="card">
                        <h1>Hello from CodeX</h1>
                        <p>Edit HTML, CSS, or JavaScript and preview live offline.</p>
                        <button id="pulseBtn">Test Interaction</button>
                      </main>
                      <script src="script.js"></script>
                    </body>
                    </html>
                """.trimIndent() + "\n",
                "styles.css" to """
                    * { box-sizing: border-box; margin: 0; padding: 0; }
                    body {
                      min-height: 100vh;
                      display: grid;
                      place-items: center;
                      background: #10131D;
                      color: #F8FAFC;
                      font-family: system-ui, sans-serif;
                      padding: 24px;
                    }
                    .card {
                      background: #171C2B;
                      border: 1px solid #8B5CF655;
                      border-radius: 16px;
                      padding: 28px;
                      max-width: 420px;
                      text-align: center;
                    }
                    h1 { color: #A78BFA; margin-bottom: 12px; }
                    p { color: #94A3B8; margin-bottom: 20px; line-height: 1.5; }
                    button {
                      background: #8B5CF6;
                      color: #FFFFFF;
                      border: none;
                      border-radius: 10px;
                      padding: 12px 20px;
                      font-weight: 600;
                    }
                """.trimIndent() + "\n",
                "script.js" to """
                    document.getElementById("pulseBtn").addEventListener("click", function () {
                      console.log("Button clicked in offline WebView!");
                      this.textContent = "Running Offline ✓";
                    });
                """.trimIndent() + "\n",
            ),
        ),
        ProjectTemplate(
            id = "html_portfolio",
            language = ProjectLanguage.HTML,
            title = "Portfolio",
            subtitle = "Developer portfolio with local SVG badge and neon styling",
            entryFile = "index.html",
            files = mapOf(
                "index.html" to """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                      <meta charset="UTF-8" />
                      <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                      <title>Developer Portfolio</title>
                      <link rel="stylesheet" href="styles.css" />
                    </head>
                    <body>
                      <header class="hero">
                        <img src="assets/badge.svg" alt="Profile emblem" width="64" height="64" />
                        <h1>Mobile &amp; Systems Developer</h1>
                        <p>Building fast, offline-first software and clean user interfaces.</p>
                      </header>
                      <section class="projects">
                        <article class="tile">
                          <h2>Offline Compiler</h2>
                          <p>Embedded Java &amp; Python 3 execution inside Android.</p>
                        </article>
                        <article class="tile">
                          <h2>Design System</h2>
                          <p>Obsidian dark palette with neon violet typography.</p>
                        </article>
                      </section>
                    </body>
                    </html>
                """.trimIndent() + "\n",
                "styles.css" to """
                    body {
                      background: #0B0D14;
                      color: #F8FAFC;
                      font-family: system-ui, sans-serif;
                      padding: 24px;
                      line-height: 1.6;
                    }
                    .hero {
                      background: linear-gradient(135deg, #171C2B, #1E1633);
                      border: 1px solid #A78BFA44;
                      border-radius: 18px;
                      padding: 24px;
                      margin-bottom: 20px;
                    }
                    .hero h1 { color: #A78BFA; margin-top: 12px; font-size: 1.5rem; }
                    .hero p { color: #94A3B8; margin-top: 6px; }
                    .projects { display: grid; gap: 14px; }
                    .tile {
                      background: #10131D;
                      border: 1px solid #38BDF844;
                      border-radius: 14px;
                      padding: 18px;
                    }
                    .tile h2 { color: #38BDF8; font-size: 1.1rem; margin-bottom: 6px; }
                    .tile p { color: #94A3B8; font-size: 0.95rem; }
                """.trimIndent() + "\n",
                "assets/badge.svg" to """
                    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">
                      <rect width="64" height="64" rx="16" fill="#171C2B"/>
                      <path d="M18 20L30 32L18 44M34 44H46" stroke="#A78BFA" stroke-width="5" stroke-linecap="round" stroke-linejoin="round" fill="none"/>
                    </svg>
                """.trimIndent() + "\n",
            ),
        ),
        ProjectTemplate(
            id = "html_landing",
            language = ProjectLanguage.HTML,
            title = "Landing Page",
            subtitle = "Product launch landing page with hero CTA and feature grid",
            entryFile = "index.html",
            files = mapOf(
                "index.html" to """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                      <meta charset="UTF-8" />
                      <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                      <title>Product Landing Page</title>
                      <link rel="stylesheet" href="styles.css" />
                    </head>
                    <body>
                      <nav class="nav">
                        <span class="brand">NovaKit</span>
                        <a class="cta" href="#features">Explore</a>
                      </nav>
                      <section class="banner">
                        <span class="pill">100% OFFLINE ENGINE</span>
                        <h1>Ship Clean Code Anywhere</h1>
                        <p>Zero latency previews, modular stylesheets, and instant local rendering.</p>
                      </section>
                      <section id="features" class="grid">
                        <div class="box"><h3>Fast Build</h3><p>Compile and preview in milliseconds.</p></div>
                        <div class="box"><h3>Zero Cloud</h3><p>All assets stay safely on your device.</p></div>
                      </section>
                    </body>
                    </html>
                """.trimIndent() + "\n",
                "styles.css" to """
                    * { box-sizing: border-box; margin: 0; padding: 0; }
                    body { background: #0B0D14; color: #F8FAFC; font-family: system-ui, sans-serif; padding: 20px; }
                    .nav { display: flex; justify-content: space-between; align-items: center; margin-bottom: 28px; }
                    .brand { font-weight: 800; color: #A78BFA; font-size: 1.2rem; }
                    .cta { background: #8B5CF6; color: #fff; text-decoration: none; padding: 8px 16px; border-radius: 999px; font-size: 0.9rem; }
                    .banner { padding: 24px; border-radius: 18px; background: #10131D; border: 1px solid #8B5CF655; margin-bottom: 20px; }
                    .pill { font-size: 0.72rem; letter-spacing: 1px; color: #38BDF8; font-weight: 700; }
                    .banner h1 { margin: 10px 0; font-size: 1.7rem; }
                    .banner p { color: #94A3B8; line-height: 1.5; }
                    .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 12px; }
                    .box { background: #171C2B; padding: 16px; border-radius: 14px; }
                    .box h3 { color: #A78BFA; margin-bottom: 6px; }
                    .box p { color: #94A3B8; font-size: 0.9rem; }
                """.trimIndent() + "\n",
            ),
        ),
        ProjectTemplate(
            id = "html_responsive",
            language = ProjectLanguage.HTML,
            title = "Responsive Website",
            subtitle = "Multi-page site (index.html + about.html) with relative navigation",
            entryFile = "index.html",
            files = mapOf(
                "index.html" to """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                      <meta charset="UTF-8" />
                      <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                      <title>Responsive Multi-Page Site</title>
                      <link rel="stylesheet" href="styles.css" />
                    </head>
                    <body>
                      <header class="topbar">
                        <strong>CodeX Site</strong>
                        <nav>
                          <a href="index.html" class="active">Home</a>
                          <a href="about.html">About</a>
                        </nav>
                      </header>
                      <main class="container">
                        <h1>Responsive Grid Layout</h1>
                        <p>Navigate between local HTML files using relative links.</p>
                        <div class="cards">
                          <div class="card">Fluid Column 1</div>
                          <div class="card">Fluid Column 2</div>
                          <div class="card">Fluid Column 3</div>
                        </div>
                      </main>
                    </body>
                    </html>
                """.trimIndent() + "\n",
                "about.html" to """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                      <meta charset="UTF-8" />
                      <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                      <title>About - Responsive Site</title>
                      <link rel="stylesheet" href="styles.css" />
                    </head>
                    <body>
                      <header class="topbar">
                        <strong>CodeX Site</strong>
                        <nav>
                          <a href="index.html">Home</a>
                          <a href="about.html" class="active">About</a>
                        </nav>
                      </header>
                      <main class="container">
                        <h1>About Page</h1>
                        <p>Loaded offline from relative file <code>about.html</code>.</p>
                        <a class="back-btn" href="index.html">Back to Home</a>
                      </main>
                    </body>
                    </html>
                """.trimIndent() + "\n",
                "styles.css" to """
                    * { box-sizing: border-box; margin: 0; padding: 0; }
                    body { background: #0B0D14; color: #F8FAFC; font-family: system-ui, sans-serif; }
                    .topbar { display: flex; justify-content: space-between; align-items: center; padding: 16px 20px; background: #10131D; border-bottom: 1px solid #1E293B; }
                    .topbar nav { display: flex; gap: 14px; }
                    .topbar a { color: #94A3B8; text-decoration: none; font-weight: 600; }
                    .topbar a.active { color: #A78BFA; }
                    .container { padding: 20px; max-width: 840px; margin: 0 auto; }
                    h1 { color: #38BDF8; margin-bottom: 10px; }
                    p { color: #94A3B8; margin-bottom: 18px; }
                    .cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: 12px; }
                    .card { background: #171C2B; border: 1px solid #8B5CF644; border-radius: 12px; padding: 20px; text-align: center; }
                    .back-btn { display: inline-block; background: #8B5CF6; color: #fff; padding: 10px 16px; border-radius: 10px; text-decoration: none; }
                """.trimIndent() + "\n",
            ),
        ),

        // ==================== CSS ====================
        ProjectTemplate(
            id = "css_lab",
            language = ProjectLanguage.CSS,
            title = "CSS Styling Lab",
            subtitle = "Dedicated CSS3 stylesheet linked to local preview HTML",
            entryFile = "styles.css",
            files = mapOf(
                "styles.css" to """
                    body {
                      background: #10131D;
                      color: #A78BFA;
                      font-family: sans-serif;
                      margin: 0;
                      min-height: 100vh;
                      display: flex;
                      align-items: center;
                      justify-content: center;
                    }

                    .showcase {
                      background: #171C2B;
                      border: 1px solid #8B5CF6;
                      border-radius: 16px;
                      padding: 28px;
                      text-align: center;
                      box-shadow: 0 12px 32px rgba(139, 92, 246, 0.25);
                    }

                    .accent {
                      color: #38BDF8;
                    }
                """.trimIndent() + "\n",
                "index.html" to """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                      <meta charset="UTF-8" />
                      <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                      <title>CSS Styling Lab</title>
                      <link rel="stylesheet" href="styles.css" />
                    </head>
                    <body>
                      <div class="showcase">
                        <h1>CSS3 Live Preview</h1>
                        <p class="accent">Styled locally via styles.css</p>
                      </div>
                    </body>
                    </html>
                """.trimIndent() + "\n",
            ),
        ),
    )

    fun templatesFor(language: ProjectLanguage): List<ProjectTemplate> =
        allTemplates.filter { it.language == language }

    fun findById(id: String): ProjectTemplate? =
        allTemplates.firstOrNull { it.id == id }
}

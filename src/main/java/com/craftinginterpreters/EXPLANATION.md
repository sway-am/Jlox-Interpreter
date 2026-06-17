# Jlox Interpreter - Detailed Explanation

**A Study Guide for Crafting Interpreters (Java Implementation)**  
**Last Updated:** 2026-06-17

---

## Table of Contents

1. [Introduction](#1-introduction)
2. [The Interpreter Pipeline](#2-the-interpreter-pipeline)
3. [Phase 1: Lexical Analysis (Scanning)](#3-phase-1-lexical-analysis-scanning)
4. [Phase 2: Syntax Analysis (Parsing)](#4-phase-2-syntax-analysis-parsing)
5. [Phase 3: Semantic Analysis (AST)](#5-phase-3-semantic-analysis-ast)
6. [Phase 4: Interpretation](#6-phase-4-interpretation)
7. [Variables and Environments](#7-variables-and-environments)
8. [Error Handling](#8-error-handling)
9. [Example: Full Program Execution](#9-example-full-program-execution)
10. [Key Concepts Summary](#10-key-concepts-summary)

---

## 1. Introduction

### What is Jlox?

Jlox is a **tree-walk interpreter** for the **Lox programming language** - a simple scripting language designed for teaching compiler/interpreter construction. By working through Jlox, you learn:

- How source code is transformed into executable instructions
- The classic compiler pipeline: **Scan → Parse → Interpret**
- Essential patterns: **Visitor**, **Recursive Descent**, **Environment Chains**
- How real languages (Python, Ruby, early JavaScript) work under the hood

### What Does "Tree-Walk" Mean?

A tree-walk interpreter:
1. Builds an **Abstract Syntax Tree (AST)** from source code
2. **Walks the tree recursively** to execute each node
3. Directly computes results (no bytecode, no machine code)

This contrasts with:
- **Bytecode compilers** (Python, Java): AST → bytecode → VM executes
- **Native compilers** (C, Rust): AST → machine code → CPU executes

Tree-walk interpreters are simpler but slower - perfect for learning!

### The Lox Language

Lox supports:
- **Variables**: `var x = 5;`
- **Expressions**: Arithmetic, comparison, logic
- **Print statements**: `print x + 3;`
- **Blocks**: `{ var y = 10; print y; }`
- **Control flow**: `if`, `while`, `for` (to be implemented)
- **Functions**: `fun add(a, b) { return a + b; }` (to be implemented)
- **Classes**: OOP with inheritance (to be implemented)

---

## 2. The Interpreter Pipeline

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│  Source     │────▶│   Scanner   │────▶│   Parser    │────▶│    AST      │
│  Code       │     │  (Lexing)   │     │  (Parsing)  │     │  (Tree)     │
└─────────────┘     └─────────────┘     └─────────────┘     └─────────────┘
                                                                   │
                                                                   ▼
┌─────────────┐     ┌─────────────┐                           ┌─────────────┐
│   Output    │◀────│  Runtime    │◀──────────────────────────│  Interpreter│
│  (stdout)   │     │  Errors     │                           │  (Walking)  │
└─────────────┘     └─────────────┘                           └─────────────┘
```

### Step-by-Step Flow

| Step | Component | Input | Output | Purpose |
|------|-----------|-------|--------|---------|
| 1 | Scanner | Source string | List<Token> | Break text into words |
| 2 | Parser | List<Token> | List<Stmt> (AST) | Build syntax tree |
| 3 | Interpreter | List<Stmt> | void (side effects) | Execute tree |

### The `run()` Method in `Lox.java`

```java
private static void run(String source) {
    // Step 1: Scan
    Scanner scanner = new Scanner(source);
    List<Token> tokens = scanner.scanTokens();
    
    if (hadError) return;
    
    // Step 2: Parse
    Parser parser = new Parser(tokens);
    List<Stmt> statements = parser.parse();
    
    if (hadError) return;
    
    // Step 3: Interpret
    interpreter.interpret(statements);
}
```

**Key Insight:** Each stage is independent. If scanning fails, we don't parse. If parsing fails, we don't interpret.

---

## 3. Phase 1: Lexical Analysis (Scanning)

### What is a Token?

A **token** is the smallest meaningful unit of a language, like a "word" in source code.

Examples:
```lox
var x = 5 + "hello";
```

Tokens:
```
VAR    "var"
ID     "x"
EQUAL  "="
NUMBER 5
PLUS   "+"
STRING "hello"
SEMI   ";"
EOF    (end of file)
```

### The Scanner's Job

The `Scanner` class reads characters and groups them into tokens:

```
Character Stream:  v  a  r     x  =  5  +  "  h  e  "  ;
                        ↓
Token Stream:     VAR   ID   EQUAL   NUMBER   PLUS   STRING   SEMI
```

### Scanner Algorithm

```java
public List<Token> scanTokens() {
    while (!isAtEnd()) {
        start = current;      // Mark beginning of token
        scanToken();          // Recognize one token
    }
    tokens.add(new Token(EOF, "", null, line));
    return tokens;
}
```

### How `scanToken()` Works

```java
private void scanToken() {
    char c = advance();  // Get current character
    switch (c) {
        case '(': addToken(LEFT_PAREN); break;
        case '+': addToken(PLUS); break;
        
        // Two-character tokens
        case '=':
            addToken(match('=') ? EQUAL_EQUAL : EQUAL);
            break;
        
        // Strings
        case '"': string(); break;
        
        // Numbers
        default:
            if (isDigit(c)) number();
            else if (isAlpha(c)) identifier();
            else error();
    }
}
```

### Key Scanner Methods

| Method | What It Does | Example |
|--------|-------------|---------|
| `advance()` | Move forward, return char | `source.charAt(current++)` |
| `match(expected)` | Consume if matches | `if (peek() == '=') current++` |
| `peek()` | Look at current char | `source.charAt(current)` |
| `addToken(type)` | Create token | `tokens.add(new Token(...))` |

### Token Types

```java
public enum TokenType {
    // Single-char: ( ) { } , . - + ; / *
    // Two-char:    ! != == > >= < <=
    // Literals:    IDENTIFIER STRING NUMBER
    // Keywords:    AND CLASS ELSE FALSE FUN FOR IF NIL OR PRINT RETURN SUPER THIS TRUE VAR WHILE
    // Special:     EOF
}
```

### Example: Scanning `var count = 42;`

```
1. 'v' → identifier() → scan "var" → KEYWORD: VAR
2. ' ' → ignore (whitespace)
3. 'c' → identifier() → scan "count" → IDENTIFIER
4. ' ' → ignore
5. '=' → EQUAL token
6. ' ' → ignore
7. '4' → number() → scan "42" → NUMBER(42.0)
8. ';' → SEMICOLON token
9. EOF → EOF token
```

**Tokens Produced:**
```
[VAR, IDENTIFIER("count"), EQUAL, NUMBER(42.0), SEMICOLON, EOF]
```

---

## 4. Phase 2: Syntax Analysis (Parsing)

### What is Parsing?

**Parsing** transforms a flat list of tokens into a hierarchical **Abstract Syntax Tree (AST)** that represents the program's structure.

Example:
```lox
(1 + 2) * 3
```

AST:
```
      *
     / \
    +   3
   / \
  1   2
```

### Why a Tree?

Trees naturally represent **nested expressions**. The tree structure encodes:
- **Operator precedence**: `*` binds tighter than `+`
- **Grouping**: Parentheses create sub-trees
- **Evaluation order**: Deep nodes evaluated first

### The Parser's Job

```java
List<Stmt> parse() {
    List<Stmt> statements = new ArrayList<>();
    try {
        while (!isAtEnd()) {
            statements.add(declaration());
        }
    } catch (ParseError error) {
        return null;  // Error already reported
    }
    return statements;
}
```

### Recursive Descent Parsing

The parser uses **recursive descent** - one method per grammar rule, calling each other recursively.

**Grammar (simplified):**
```
expression  → assignment
assignment  → equality ( "=" assignment )?
equality    → comparison ( ( "!=" | "==" ) comparison )*
comparison  → term ( ( ">" | ">=" | "<" | "<=" ) term )*
term        → factor ( ( "-" | "+" ) factor )*
factor      → unary ( ( "/" | "*" ) unary )*
unary       → ( "!" | "-" ) unary | primary
primary     → NUMBER | STRING | true | false | nil | IDENTIFIER | "(" expression ")"
```

### How Precedence Works

Each grammar rule calls the **next higher precedence** level:

```
expression()     → calls → assignment()   [lowest precedence]
assignment()     → calls → equality()
equality()       → calls → comparison()
comparison()     → calls → term()
term()           → calls → factor()
factor()         → calls → unary()
unary()          → calls → primary()      [highest precedence]
```

**Example:** `1 + 2 * 3`

```
expression()
  └─ assignment()
       └─ equality()
            └─ comparison()
                 └─ term()          [sees "1 + ..." - doesn't consume "+"]
                      └─ factor()
                           └─ unary()
                                └─ primary() → returns Literal(1)
                           └─ loop: no "*" or "/", return
                 └─ loop: sees "+", builds Binary(1, +, ...calls term()...)
                      └─ factor()
                           └─ unary()
                                └─ primary() → returns Literal(2)
                           └─ loop: sees "*", builds Binary(2, *, ...calls unary()...)
                                └─ primary() → returns Literal(3)
                           └─ returns Binary(2, *, 3)
                 └─ returns Binary(1, +, Binary(2, *, 3))
```

Result AST:
```
    +
   / \
  1   *
     / \
    2   3
```

**This is correct!** Multiplication happens before addition.

### Assignment: Right-Associative

Assignment is **right-associative**: `a = b = c` means `a = (b = c)`, not `(a = b) = c`.

Implemented by **recursive call** on the right side:

```java
private Expr assignment() {
    Expr expr = equality();
    
    if (match(EQUAL)) {
        Token equals = previous();
        Expr value = assignment();  // Recursive!
        
        if (expr instanceof Expr.Variable) {
            return new Expr.Assign(((Expr.Variable) expr).name, value);
        }
        error(equals, "Invalid assignment target");
    }
    
    return expr;
}
```

**Trace:** `a = b = 5`

```
assignment()
├─ equality() → Variable("a")
├─ match(EQUAL) → true
├─ assignment()  [recursive]
│   ├─ equality() → Variable("b")
│   ├─ match(EQUAL) → true
│   ├─ assignment()  [recursive]
│   │   └─ equality() → Literal(5)
│   │   └─ return Literal(5)
│   ├─ return Assign("b", 5)
└─ return Assign("a", Assign("b", 5))
```

### Statements vs Expressions

**Expression:** Produces a value (`1 + 2`, `x`, `"hello"`)

**Statement:** Does something (print, declare variable, block)

The parser distinguishes them:

```java
private Stmt statement() {
    if (match(PRINT)) return printStatement();
    if (match(LEFT_BRACE)) return new Stmt.Block(block());
    return expressionStatement();  // expression followed by ;
}
```

### Parsing Statements

| Statement | Grammar | AST Node |
|-----------|---------|----------|
| Print | `"print" expression ";"` | `Stmt.Print` |
| Var | `"var" IDENTIFIER ( "=" expression )? ";"` | `Stmt.Var` |
| Expression | `expression ";"` | `Stmt.Expression` |
| Block | `"{" declaration* "}"` | `Stmt.Block` |

### Block Parsing

Blocks introduce **scope** (covered later):

```java
private List<Stmt> block() {
    List<Stmt> statements = new ArrayList<>();
    while (!check(RIGHT_BRACE) && !isAtEnd()) {
        statements.add(declaration());
    }
    consume(RIGHT_BRACE, "Expected '}' after block");
    return statements;
}
```

### Error Recovery: Synchronization

When a parse error occurs, we don't want to abort - we want to continue parsing to find more errors:

```java
private void synchronize() {
    advance();
    while (!isAtEnd()) {
        if (previous().type == SEMICOLON) return;
        
        switch (peek().type) {
            case CLASS: case FUN: case VAR: case IF:
            case WHILE: case PRINT: case RETURN:
                return;  // Found next statement
        }
        advance();  // Skip this token
    }
}
```

This skips tokens until we find a statement boundary.

---

## 5. Phase 3: Semantic Analysis (AST)

### What is an AST?

An **Abstract Syntax Tree** is a tree representation of the source code's structure. Each node represents a language construct.

**Example Source:**
```lox
var x = 5 + 3;
print x * 2;
```

**AST:**
```
Statements:
├─ Var("x")
│    └─ Binary(+)
│         ├─ Literal(5)
│         └─ Literal(3)
└─ Print
    └─ Binary(*)
         ├─ Variable("x")
         └─ Literal(2)
```

### The Visitor Pattern

The **Visitor pattern** lets us add operations to the AST without modifying node classes.

**Interface:**
```java
interface Visitor<R> {
    R visitBinaryExpr(Binary expr);
    R visitGroupingExpr(Grouping expr);
    R visitLiteralExpr(Literal expr);
    R visitUnaryExpr(Unary expr);
    R visitVariableExpr(Variable expr);
    R visitAssignExpr(Assign expr);
}
```

**Node Implementation:**
```java
static class Binary extends Expr {
    final Expr left;
    final Token operator;
    final Expr right;
    
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitBinaryExpr(this);
    }
}
```

**Why This Design?**

1. **Separation of concerns:** AST nodes are data; visitors are operations
2. **Extensibility:** Add new visitors (print, evaluate, optimize) without touching nodes
3. **Type safety:** Each visit method knows the exact node type

### Expression Nodes

| Node | Fields | Meaning |
|------|--------|---------|
| `Literal` | `Object value` | A raw value: number, string, true, false, nil |
| `Variable` | `Token name` | A variable reference |
| `Assign` | `Token name, Expr value` | A variable assignment |
| `Unary` | `Token operator, Expr right` | Negation or logical not |
| `Binary` | `Expr left, Token operator, Expr right` | Arithmetic, comparison, equality |
| `Grouping` | `Expr expression` | Parenthesized expression |

### Statement Nodes

| Node | Fields | Meaning |
|------|--------|---------|
| `Expression` | `Expr expression` | Standalone expression |
| `Print` | `Expr expression` | Print statement |
| `Var` | `Token name, Expr initializer` | Variable declaration |
| `Block` | `List<Stmt> statements` | Block of statements |
| `If` | `Expr condition, Stmt thenBranch, Stmt elseBranch` | Conditional |
| `While` | `Expr condition, Stmt body` | Loop |
| `Function` | `Token name, List<Token> params, List<Stmt> body` | Function definition |
| `Return` | `Token keyword, Expr value` | Return statement |
| `Class` | `Token name, List<Function> methods` | Class definition |

---

## 6. Phase 4: Interpretation

### How Interpretation Works

The `Interpreter` class implements the Visitor pattern to **execute** the AST:

```java
public class Interpreter implements Expr.Visitor<Object>, Stmt.Visitor<Void> {
    
    void interpret(List<Stmt> statements) {
        for (Stmt statement : statements) {
            execute(statement);
        }
    }
    
    private void execute(Stmt stmt) {
        stmt.accept(this);  // Dispatch to visitor method
    }
}
```

### Evaluating Expressions

Expression evaluation is **recursive** - evaluate children first, then combine:

```java
@Override
public Object visitBinaryExpr(Expr.Binary expr) {
    Object left = evaluate(expr.left);   // Recurse left
    Object right = evaluate(expr.right); // Recurse right
    return switch (expr.operator.type) {
        case PLUS -> (double)left + (double)right;
        case STAR -> (double)left * (double)right;
        // ... more operators
    };
}
```

**Example:** `(5 + 3) * 2`

```
visitBinaryExpr(*)
├─ evaluate(left) → visitBinaryExpr(+)
│   ├─ evaluate(left) → visitLiteralExpr(5) → 5.0
│   ├─ evaluate(right) → visitLiteralExpr(3) → 3.0
│   └─ return 8.0
├─ evaluate(right) → visitLiteralExpr(2) → 2.0
└─ return 16.0
```

### Executing Statements

Statements produce **side effects** (printing, storing variables):

```java
@Override
public Void visitPrintStmt(Stmt.Print stmt) {
    Object value = evaluate(stmt.expression);
    System.out.println(stringify(value));
    return null;  // No value, just side effect
}

@Override
public Void visitVarStmt(Stmt.Var stmt) {
    Object value = null;
    if (stmt.initializer != null) {
        value = evaluate(stmt.initializer);
    }
    environment.define(stmt.name.lexeme, value);
    return null;
}
```

### Variable Access

```java
@Override
public Object visitVariableExpr(Expr.Variable expr) {
    return environment.get(expr.name);
}

@Override
public Object visitAssignExpr(Expr.Assign expr) {
    Object value = evaluate(expr.value);
    environment.assign(expr.name, value);
    return value;
}
```

### Block Scoping

Blocks create **new environments**:

```java
@Override
public Void visitBlockStmt(Stmt.Block stmt) {
    executeBlock(stmt.statements, new Environment(environment));
    return null;
}

void executeBlock(List<Stmt> statements, Environment environment) {
    Environment previous = this.environment;
    try {
        this.environment = environment;
        for (Stmt statement : statements) {
            execute(statement);
        }
    } finally {
        this.environment = previous;  // Restore after block
    }
}
```

---

## 7. Variables and Environments

### What is an Environment?

An **environment** is a runtime data structure that stores variable bindings (name → value pairs).

```java
public class Environment {
    final Environment enclosing;  // Parent scope
    private final Map<String, Object> values = new HashMap<>();
}
```

### Environment Chain

```
Global Environment
├── values: {"x": 5}
└── enclosing: null
    │
    └── Block Environment
        ├── values: {"y": 10}
        └── enclosing: → Global Environment
            │
            └── Function Environment
                ├── values: {"a": 1, "b": 2}
                └── enclosing: → Block Environment
```

### Operations

| Operation | What It Does | Code |
|-----------|-------------|------|
| `define(name, value)` | Create new variable in current scope | `values.put(name, value)` |
| `get(name)` | Look up variable (current → parent → ...) | Recursive up the chain |
| `assign(name, value)` | Update existing variable | Search chain, update where found |

### Variable Lookup

```java
Object get(Token name) {
    if (values.containsKey(name.lexeme)) {
        return values.get(name.lexeme);  // Found locally
    }
    if (enclosing != null) {
        return enclosing.get(name);  // Search parent
    }
    throw new RuntimeError(name, "Undefined variable '" + name.lexeme + "'.");
}
```

### Lexical Scoping

Lox uses **lexical scoping**: a variable is resolved by looking at the **source code structure**, not runtime call stack.

```lox
var a = "global";

{
    var a = "block";
    print a;  // "block" - inner scope wins
}

print a;  // "global" - outer scope
```

The environment chain mirrors the **lexical nesting** of blocks in source code.

---

## 8. Error Handling

### Three Types of Errors

| Type | When | Example | Handler |
|------|------|---------|---------|
| **Lexical** | Scanning | `var x = @;` | `Lox.error(line, "Unexpected character")` |
| **Syntax** | Parsing | `var = 5;` | `Lox.error(token, "Expect variable name")` |
| **Runtime** | Execution | `print undefinedVar;` | `throw new RuntimeError(token, message)` |

### Error Reporting

```java
static void error(int line, String message) {
    report(line, "", message);
}

static void error(Token token, String message) {
    if (token.type == TokenType.EOF) {
        report(token.line, " at the end", message);
    } else {
        report(token.line, "at '" + token.lexeme + "' ", message);
    }
}

private static void report(int line, String where, String message) {
    System.err.println("[line " + line + "] " + where + message);
    hadError = true;
}
```

### Error Exit Codes

| Code | Meaning |
|------|---------|
| 0 | Success |
| 64 | Usage error (wrong arguments) |
| 65 | Compile error (lexical/syntax) |
| 70 | Runtime error |

### Runtime Error Propagation

```java
try {
    interpreter.interpret(statements);
} catch (RuntimeError error) {
    Lox.runtimeError(error);
    hadRuntimeError = true;
}
```

---

## 9. Example: Full Program Execution

### Source Code

```lox
// variables.lox
var first = 1;
var second = 2;

{
    var temp = first;
    first = second;
    second = temp;
}

print first;
print second;
```

### Step 1: Scanning

```
Tokens:
[VAR, IDENTIFIER("first"), EQUAL, NUMBER(1), SEMICOLON,
 VAR, IDENTIFIER("second"), EQUAL, NUMBER(2), SEMICOLON,
 LEFT_BRACE,
 VAR, IDENTIFIER("temp"), EQUAL, IDENTIFIER("first"), SEMICOLON,
 IDENTIFIER("first"), EQUAL, IDENTIFIER("second"), SEMICOLON,
 IDENTIFIER("second"), EQUAL, IDENTIFIER("temp"), SEMICOLON,
 RIGHT_BRACE,
 PRINT, IDENTIFIER("first"), SEMICOLON,
 PRINT, IDENTIFIER("second"), SEMICOLON,
 EOF]
```

### Step 2: Parsing

```
AST:
Statements:
├─ Var("first", Literal(1))
├─ Var("second", Literal(2))
├─ Block([
│    ├─ Var("temp", Variable("first"))
│    ├─ Expression(Assign("first", Variable("second")))
│    ├─ Expression(Assign("second", Variable("temp")))
│  ])
├─ Print(Variable("first"))
└─ Print(Variable("second"))
```

### Step 3: Interpretation

#### Initial State
```
Global Environment: {}
```

#### Execute `var first = 1`
```
Global Environment: {"first": 1.0}
```

#### Execute `var second = 2`
```
Global Environment: {"first": 1.0, "second": 2.0}
```

#### Execute Block
```
Create new Environment (enclosing = Global)
Block Environment: {}
```

#### Execute `var temp = first`
```
evaluate(Variable("first")):
  - Block env doesn't have "first"
  - Check enclosing (Global) → found: 1.0

Block Environment: {"temp": 1.0}
```

#### Execute `first = second`
```
evaluate(Variable("second")) → 2.0 (from Global)
assign("first", 2.0):
  - Block env doesn't have "first"
  - Check enclosing (Global) → found, update

Global Environment: {"first": 2.0, "second": 2.0}
```

#### Execute `second = temp`
```
evaluate(Variable("temp")) → 1.0 (from Block)
assign("second", 1.0):
  - Block env doesn't have "second"
  - Check enclosing (Global) → found, update

Global Environment: {"first": 2.0, "second": 1.0}
```

#### Exit Block
```
Block Environment destroyed
Global Environment: {"first": 2.0, "second": 1.0}
```

#### Execute `print first`
```
evaluate(Variable("first")) → 2.0
Output: 2
```

#### Execute `print second`
```
evaluate(Variable("second")) → 1.0
Output: 1
```

### Final Output
```
2
1
```

**The swap worked!** Variables in outer scope were modified via inner scope assignments.

---

## 10. Key Concepts Summary

### Compiler Pipeline

```
Source → Scanner → Tokens → Parser → AST → Interpreter → Output
```

Each phase:
- **Scanner:** Characters → Tokens (words)
- **Parser:** Tokens → AST (tree structure)
- **Interpreter:** AST → Execution (walk tree)

### Design Patterns

| Pattern | Purpose | Example |
|---------|---------|---------|
| **Visitor** | Add operations to AST without modification | `Expr.Visitor`, `Stmt.Visitor` |
| **Recursive Descent** | Parse using recursive methods | `expression()`, `term()`, `factor()` |
| **Chain of Responsibility** | Delegate up environment chain | `Environment.get()` |
| **Interpreter** | Represent grammar as classes | `Expr`, `Stmt` hierarchy |

### Operators and Precedence

```
Lowest → Highest:
assignment (=)
equality (==, !=)
comparison (<, >, <=, >=)
term (+, -)
factor (*, /)
unary (!, -)
primary (literals, identifiers, grouping)
```

### Variable Resolution

```
Global Scope
└── Block Scope
    └── Function Scope

Lookup: current → enclosing → enclosing... → error
```

### Error Types

| Phase | Error Type | Example |
|-------|-----------|---------|
| Scan | Lexical | `@`, `$`, unterminated string |
| Parse | Syntax | Missing `)`, `;`, invalid expression |
| Interpret | Runtime | Undefined variable, type error |

---

## Quick Reference: Method Call Chains

### Main Pipeline
```
Lox.run()
→ Scanner.scanTokens()
→ Parser.parse()
→ Interpreter.interpret()
```

### Expression Evaluation
```
evaluate(expr)
→ expr.accept(this)
→ visitXxxExpr()
→ evaluate(child expressions)
→ return value
```

### Statement Execution
```
execute(stmt)
→ stmt.accept(this)
→ visitXxxStmt()
→ side effect (print, define, assign)
→ return null
```

### Variable Lookup
```
visitVariableExpr()
→ environment.get(name)
→ check local map
→ delegate to enclosing
→ return value or throw
```

---

**End of Explanation Guide**

Use this document to understand how Jlox transforms source code into executed programs. Refer back to WORKFLOW.md for detailed function signatures and call trees.
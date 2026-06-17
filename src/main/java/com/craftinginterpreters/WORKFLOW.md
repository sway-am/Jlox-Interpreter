# Jlox Interpreter - Workflow and Function Call Order

**Author:** Crafting Interpreters (Java Implementation)  
**Last Updated:** 2026-06-17

---

## Overview

Jlox is a tree-walk interpreter for the Lox programming language. The interpreter follows the classic compiler pipeline:

```
Source Code → Scanner → Tokens → Parser → AST → Interpreter → Output
```

---

## 1. Entry Point: `Lox.java`

### Class Purpose
Main entry point that orchestrates the entire interpretation pipeline.

### Execution Flow

```
main(String[] args)
├── runFile(String path)         [if script file provided]
│   ├── Files.readAllBytes()     [read source file]
│   └── run(String source)       [execute pipeline]
│
├── runPrompt()                  [if REPL mode]
│   ├── BufferedReader.readLine()
│   └── run(String source)       [execute pipeline per line]
│
└── run(String source)           [core pipeline - line 50-62]
    ├── new Scanner(source)
    ├── scanner.scanTokens()     → List<Token>
    ├── [if hadError] return
    ├── new Parser(tokens)
    ├── parser.parse()           → List<Stmt>
    ├── [if hadError] return
    └── interpreter.interpret()  [execute AST]
```

### Error Handling Methods

| Method | Purpose |
|--------|---------|
| `error(int line, String message)` | Report compile-time error at line |
| `error(Token token, String message)` | Report error with token context |
| `runtimeError(RuntimeError error)` | Handle runtime errors during execution |
| `report(...)` | Internal method to print and flag errors |

---

## 2. Lexical Analysis: `Scanner.java`

### Class Purpose
Converts source code characters into meaningful tokens.

### Key Data Structures

| Field | Purpose |
|-------|---------|
| `source` | Input source string |
| `tokens` | ArrayList of generated tokens |
| `start` | Start index of current lexeme |
| `current` | Current scanning position |
| `line` | Current line number for error reporting |
| `keywords` | Static map of reserved words → TokenType |

### Function Call Order

```
scanTokens()                         [line 41-49]
├── while (!isAtEnd())
│   ├── start = current
│   └── scanToken()                  [main scanning logic]
│
└── tokens.add(new Token(EOF, ...))
└── return tokens

scanToken()                          [line 153-212]
├── advance()                        [get current char]
└── switch (c)
    ├── Single-char tokens: (, ), {, }, ,, ., -, +, ;, *
    │   └── addToken(TYPE)
    │
    ├── Two-char tokens: !, =, <, >
    │   ├── match('=') ? TYPE_EQUAL : TYPE
    │   └── addToken(...)
    │
    ├── '/' slash
    │   ├── match('/') → line comment [skip to \n]
    │   ├── match('*') → blockComment()
    │   └── else → SLASH token
    │
    ├── Whitespace: ' ', '\r', '\t' → ignore
    ├── Newline: '\n' → line++
    ├── String: '"' → string()
    ├── Digit → number()
    ├── Alpha → identifier()
    └── default → error
```

### Helper Methods

| Method | Purpose |
|--------|---------|
| `advance()` | Move current forward, return previous char |
| `match(expected)` | Consume char if matches, return boolean |
| `peek()` | Look at current char without consuming |
| `peekNext()` | Look ahead one character |
| `isAtEnd()` | Check if scanning complete |
| `addToken(type, literal)` | Create and store token |
| `string()` | Scan string literal (lines 77-92) |
| `number()` | Scan numeric literal (lines 104-120) |
| `identifier()` | Scan identifier/keyword (lines 135-141) |
| `blockComment()` | Skip /* ... */ comments (lines 143-151) |

---

## 3. Token Representation: `Token.java` & `TokenType.java`

### `TokenType.java` - Token Categories

```
Single-char:   LEFT_PAREN, RIGHT_PAREN, LEFT_BRACE, RIGHT_BRACE,
               COMMA, DOT, MINUS, PLUS, SEMICOLON, SLASH, STAR

Two-char:      BANG, BANG_EQUAL, EQUAL, EQUAL_EQUAL,
               GREATER, GREATER_EQUAL, LESS, LESS_EQUAL

Literals:      IDENTIFIER, STRING, NUMBER

Keywords:      AND, CLASS, ELSE, FALSE, FUN, FOR, IF, NIL, OR,
               PRINT, RETURN, SUPER, THIS, TRUE, VAR, WHILE

Special:       EOF
```

### `Token.java` - Token Structure

```java
Token(TokenType type, String lexeme, Object literal, int line)
```

| Field | Description |
|-------|-------------|
| `type` | TokenType enum value |
| `lexeme` | Original source substring |
| `literal` | Parsed value (Double, String, etc.) |
| `line` | Source line for error reporting |

---

## 4. Syntax Analysis: `Parser.java`

### Class Purpose
Builds Abstract Syntax Tree (AST) from token stream using recursive descent parsing.

### Grammar Implemented (Precedence: low → high)

```
expression     → assignment
assignment     → equality ( "=" assignment )?
equality       → comparison ( ( "!=" | "==" ) comparison )*
comparison     → term ( ( ">" | ">=" | "<" | "<=" ) term )*
term           → factor ( ( "-" | "+" ) factor )*
factor         → unary ( ( "/" | "*" ) unary )*
unary          → ( "!" | "-" ) unary | primary
primary        → NUMBER | STRING | "true" | "false" | "nil"
               | IDENTIFIER | "(" expression ")"
```

### Main Parsing Flow

```
parse()                              [line 32-44]
├── statements = new ArrayList<>()
├── while (!isAtEnd())
│   └── statements.add(declaration())
├── return statements
└── [catch ParseError] → return null

declaration()                        [line 73-81]
├── try
│   ├── if (match(VAR)) → varDeclaration()
│   └── else → statement()
└── catch ParseError → synchronize(), return null

statement()                          [line 46-50]
├── if (match(PRINT)) → printStatement()
├── if (match(LEFT_BRACE)) → new Stmt.Block(block())
└── else → expressionStatement()
```

### Statement Parsing

```
block()                              [line 52-59]
├── statements = new ArrayList<>()
├── while (!check(RIGHT_BRACE) && !isAtEnd())
│   └── statements.add(declaration())
├── consume(RIGHT_BRACE, ...)
└── return statements

printStatement()                     [line 61-65]
├── expression()
├── consume(SEMICOLON, ...)
└── return new Stmt.Print(expr)

expressionStatement()                [line 67-71]
├── expression()
├── consume(SEMICOLON, ...)
└── return new Stmt.Expression(expr)

varDeclaration()                     [line 83-93]
├── consume(IDENTIFIER, ...)        [get variable name]
├── if (match(EQUAL))
│   └── initializer = expression()
├── consume(SEMICOLON, ...)
└── return new Stmt.Var(name, initializer)
```

### Expression Parsing (Recursive Descent)

```
expression() → assignment()          [line 158-160]

assignment()                         [line 162-178]
├── expr = equality()
├── if (match(EQUAL))
│   ├── equals = previous()
│   ├── value = assignment()         [recursive for right-associativity]
│   ├── if (expr instanceof Variable)
│   │   └── return new Assign(name, value)
│   └── error(equals, "Invalid assignment target")
└── return expr

equality()                           [line 180-190]
├── expr = comparison()
├── while (match(BANG_EQUAL, EQUAL_EQUAL))
│   ├── operator = previous()
│   ├── right = comparison()
│   └── expr = new Expr.Binary(expr, operator, right)
└── return expr

comparison() → term()                [line 192-201]
├── while (match(GREATER, GREATER_EQUAL, LESS, LESS_EQUAL))
└── build Binary nodes

term() → factor()                    [line 203-213]
├── while (match(PLUS, MINUS))
└── build Binary nodes

factor() → unary()                   [line 215-225]
├── while (match(STAR, SLASH))
└── build Binary nodes

unary()                              [line 227-236]
├── if (match(BANG, MINUS))
│   ├── operator = previous()
│   ├── right = unary()             [recursive!]
│   └── return new Expr.Unary(operator, right)
└── return primary()

primary()                            [line 238-259]
├── match(FALSE) → new Expr.Literal(false)
├── match(TRUE) → new Expr.Literal(true)
├── match(NUMBER, STRING) → new Expr.Literal(previous().literal)
├── match(IDENTIFIER) → new Expr.Variable(previous())
├── match(LEFT_PAREN)
│   ├── expr = expression()         [recursive!]
│   ├── consume(RIGHT_PAREN, ...)
│   └── return new Expr.Grouping(expr)
└── throw error(peek(), "Expect expression.")
```

### Token Stream Navigation

| Method | Purpose |
|--------|---------|
| `peek()` | Look at current token without consuming |
| `advance()` | Move to next token, return previous |
| `previous()` | Get last consumed token |
| `check(type)` | Test if current token matches type |
| `match(types...)` | Try to consume any of given types |
| `consume(type, message)` | Require token or throw ParseError |
| `isAtEnd()` | Check if parsing complete |
| `synchronize()` | Error recovery: skip to next statement |

---

## 5. AST Node Classes

### `Expr.java` - Expression AST Nodes

All expression nodes extend abstract base class `Expr` with Visitor pattern:

```
Expr (abstract base)
├── Binary      [left: Expr, operator: Token, right: Expr]
├── Grouping    [expression: Expr]
├── Literal     [value: Object]
├── Unary       [operator: Token, right: Expr]
├── Variable    [name: Token]
└── Assign      [name: Token, value: Expr]
```

### `Stmt.java` - Statement AST Nodes

All statement nodes extend abstract base class `Stmt` with Visitor pattern:

```
Stmt (abstract base)
├── Block        [statements: List<Stmt>]
├── Class        [name: Token, methods: List<Function>]
├── Expression   [expression: Expr]
├── Function     [name: Token, params: List<Token>, body: List<Stmt>]
├── If           [condition: Expr, thenBranch: Stmt, elseBranch: Stmt]
├── Print        [expression: Expr]
├── Return       [keyword: Token, value: Expr]
├── Var          [name: Token, initializer: Expr]
└── While        [condition: Expr, body: Stmt]
```

### Visitor Pattern Structure

Each node implements `accept(Visitor<R>)`:

```java
abstract <R> R accept(Visitor<R> visitor);

// In Binary class:
<R> R accept(Visitor<R> visitor) {
    return visitor.visitBinaryExpr(this);
}
```

---

## 6. Environment: `Environment.java`

### Class Purpose
Stores and manages variable bindings with support for nested scopes (closures, blocks).

### Data Structure

```
Environment (Hash Map + Parent Reference)
├── values: Map<String, Object>   [local bindings]
└── enclosing: Environment        [parent scope, null for global]
```

### Operations

```
define(name, value)                [line 24-26]
└── values.put(name, value)        [define in current scope]

get(Token name)                    [line 16-21]
├── if (values.containsKey(name))
│   └── return values.get(name)
├── if (enclosing != null)
│   └── return enclosing.get(name)  [search parent scopes]
└── throw RuntimeError("Undefined variable")

assign(Token name, value)          [line 28-40]
├── if (values.containsKey(name))
│   └── values.put(name, value)    [update in current scope]
├── if (enclosing != null)
│   └── enclosing.assign(name, value)  [search parent scopes]
└── throw RuntimeError("Undefined variable")
```

### Scoping Model

```
Global Environment (enclosing = null)
└── Block Environment (enclosing = global)
    └── Function Environment (enclosing = block)
```

---

## 7. Interpretation: `Interpreter.java`

### Class Purpose
Evaluates the AST by implementing the Visitor pattern for all Expr and Stmt nodes.

### Key Data Structures

| Implements | Purpose |
|------------|---------|
| `Expr.Visitor<Object>` | Visits expression nodes, returns computed value |
| `Stmt.Visitor<Void>` | Visits statement nodes, returns Void (side effects only) |
| `environment` | Current Environment for variable lookup/assignment |

### Main Interpretation Flow

```
interpret(List<Stmt> statements)     [line 17-25]
├── try
│   └── for (Stmt statement : statements)
│       └── execute(statement)       [dispatch via accept()]
└── catch (RuntimeError error)
    └── Lox.runtimeError(error)

execute(Stmt stmt)                   [line 27-29]
└── stmt.accept(this)                [visitor dispatch]

executeBlock(List<Stmt>, Environment) [line 37-48]
├── previous = this.environment
├── this.environment = environment   [switch to new scope]
├── for (Stmt statement : statements)
│   └── execute(statement)
└── finally
    └── this.environment = previous  [restore scope]
```

### Expression Evaluation (Visitor Methods)

```
visitLiteralExpr(Literal expr)       [line 91-93]
└── return expr.value

visitGroupingExpr(Grouping expr)     [line 95-98]
└── return evaluate(expr.expression)

visitUnaryExpr(Unary expr)           [line 100-114]
├── right = evaluate(expr.right)
└── switch (operator.type)
    ├── MINUS: checkNumberOperand(), yield -(double)right
    ├── BANG: yield !isTruthy(right)
    └── default: yield null

visitBinaryExpr(Binary expr)         [line 116-150]
├── left = evaluate(expr.left)
├── right = evaluate(expr.right)
└── switch (operator.type)
    ├── Arithmetic: MINUS, SLASH, STAR → checkNumberOperands(), compute
    ├── PLUS: (Double+Double) | (String+String)
    ├── Comparison: LESS, GREATER, LESS_EQUAL, GREATER_EQUAL
    ├── Equality: BANG_EQUAL, EQUAL_EQUAL
    └── default: null

visitVariableExpr(Variable expr)     [line 198-201]
└── return environment.get(expr.name)

visitAssignExpr(Assign expr)         [line 203-208]
├── value = evaluate(expr.value)
├── environment.assign(expr.name, value)
└── return value
```

### Statement Execution (Visitor Methods)

```
visitPrintStmt(Print stmt)           [line 152-157]
├── value = evaluate(stmt.expression)
├── System.out.println(stringify(value))
└── return null

visitExpressionStmt(Expression stmt) [line 164-168]
├── evaluate(stmt.expression)
└── return null

visitVarStmt(Var stmt)               [line 181-191]
├── value = null
├── if (stmt.initializer != null)
│   └── value = evaluate(stmt.initializer)
├── environment.define(stmt.name.lexeme, value)
└── return null

visitBlockStmt(Block stmt)           [line 31-35]
└── executeBlock(stmt.statements, new Environment(environment))

visitIfStmt(If stmt)                 [line 175-178]
└── [TODO: evaluate condition, execute branch]

visitWhileStmt(While stmt)           [line 193-196]
└── [TODO: loop while condition is truthy]

visitFunctionStmt(Function stmt)     [line 170-173]
└── [TODO: create LoxFunction, define in environment]

visitClassStmt(Class stmt)           [line 210-213]
└── [TODO: create LoxClass, define in environment]

visitReturnStmt(Return stmt)         [line 159-162]
└── [TODO: throw Return exception with value]
```

### Helper Methods

| Method | Purpose |
|--------|---------|
| `evaluate(Expr expr)` | Dispatch expression via accept() |
| `execute(Stmt stmt)` | Dispatch statement via accept() |
| `stringify(Object)` | Convert values to printed form |
| `isTruthy(Object)` | Lox truthiness rules (nil/false = false) |
| `isEquals(Object, Object)` | Equality comparison with nil handling |
| `checkNumberOperand(Token, Object)` | Runtime type check for unary ops |
| `checkNumberOperands(Token, Object, Object)` | Runtime type check for binary ops |
| `executeBlock(List<Stmt>, Environment)` | Execute statements in new scope |

---

## 8. Runtime Error Handling: `RuntimeError.java`

### Class Purpose
Represents errors that occur during expression evaluation (not parse time).

### Structure

```java
public class RuntimeError extends RuntimeException {
    final Token token;  // Where the error occurred
    
    public RuntimeError(Token token, String message) {
        super(message);
        this.token = token;
    }
}
```

### Usage in Interpreter

```java
throw new RuntimeError(operator, "Operand must be a number.");
throw new RuntimeError(name, "Undefined variable '" + name.lexeme + "'.");
```

---

## 9. AST Printing Utility: `AstPrinter.java`

### Class Purpose
Debugging utility to visualize AST structure as parenthesized S-expressions.

### Example Output

For expression: `-(123) * (45.67)`

```
(* (- 123) (group 45.67))
```

### Visitor Implementation

Implements `Expr.Visitor<String>` to convert each node type to string representation.

---

## 10. AST Generation Tool: `GenerateAst.java`

### Class Purpose
Code generation utility that automatically creates AST node classes from a specification.

### How It Works

```
main(String[] args)
├── Define Expr types as strings
├── Define Stmt types as strings
└── defineAst(outputDir, baseName, types)
    ├── Write package declaration
    ├── Write abstract base class
    ├── defineVisitor()              [generate Visitor interface]
    └── For each type:
        └── defineType()
            ├── Generate class declaration
            ├── Generate constructor
            ├── Generate fields
            └── Generate accept() method
```

---

## Complete Execution Trace: Example Program

**Source:** `var x = 5 + 3; print x * 2;`

### Step 1: Scanning

```
Lox.run(source) → new Scanner(source) → scanTokens()

Tokens produced:
[VAR, IDENTIFIER("x"), EQUAL, NUMBER(5), PLUS, NUMBER(3), SEMICOLON,
 PRINT, IDENTIFIER("x"), STAR, NUMBER(2), SEMICOLON, EOF]
```

### Step 2: Parsing

```
Parser.parse()
├── declaration()
│   ├── match(VAR) → true
│   └── varDeclaration()
│       ├── consume(IDENTIFIER) → "x"
│       ├── match(EQUAL) → true
│       │   └── expression() → ... → Binary(NUMBER(5), PLUS, NUMBER(3))
│       └── Returns: Stmt.Var("x", Binary(...))
│
├── declaration()
│   └── statement()
│       ├── match(PRINT) → true
│       └── printStatement()
│           ├── expression() → ... → Binary(Variable("x"), STAR, NUMBER(2))
│           └── Returns: Stmt.Print(Binary(...))
│
└── Returns: List<Stmt> [Var, Print]
```

### Step 3: Interpretation

```
Interpreter.interpret(statements)
├── execute(Stmt.Var)
│   ├── visitVarStmt(var)
│   │   ├── evaluate(Binary(5+3)) → 8.0
│   │   └── environment.define("x", 8.0)
│   └── [Global env now has: {"x": 8.0}]
│
└── execute(Stmt.Print)
    ├── visitPrintStmt(print)
    │   ├── evaluate(Binary(Variable("x"), STAR, NUMBER(2)))
    │   │   ├── visitBinaryExpr()
    │   │   │   ├── left = evaluate(Variable("x"))
    │   │   │   │   └── visitVariableExpr() → environment.get("x") → 8.0
    │   │   │   ├── right = evaluate(NUMBER(2)) → 2.0
    │   │   │   └── switch(STAR) → 8.0 * 2.0 = 16.0
    │   │   └── Returns: 16.0
    │   └── System.out.println("16")
    └── Output: 16
```

---

## Function Call Summary Diagram

```
                    ┌─────────────────┐
                    │   Lox.main()    │
                    └────────┬────────┘
                             │
         ┌───────────────────┼───────────────────┐
         │                   │                   │
         ▼                   ▼                   ▼
   ┌───────────┐     ┌───────────────┐   ┌──────────────┐
   │ runFile() │     │  runPrompt()  │   │ run()        │
   └─────┬─────┘     └───────┬───────┘   └──────┬───────┘
         │                   │                   │
         └───────────────────┴───────────────────┘
                             │
                             ▼
                    ┌─────────────────┐
                    │ Scanner(source) │
                    └────────┬────────┘
                             │
                    scanTokens()
                             │
                             ▼
                    ┌─────────────────┐
                    │ List<Token>     │
                    └────────┬────────┘
                             │
                    ┌────────▼────────┐
                    │ Parser(tokens)  │
                    └────────┬────────┘
                             │
                       parse()
                             │
                             ▼
                    ┌─────────────────┐
                    │ List<Stmt>      │
                    │ (AST)           │
                    └────────┬────────┘
                             │
              ┌──────────────▼──────────────┐
              │ Interpreter.interpret()     │
              │   - environment (global)    │
              └──────────────┬──────────────┘
                             │
              ┌──────────────▼──────────────┐
              │ execute(stmt)               │
              │   → stmt.accept(this)       │
              └──────────────┬──────────────┘
                             │
    ┌────────────────────────┼────────────────────────┐
    │                        │                        │
    ▼                        ▼                        ▼
┌──────────────┐   ┌─────────────────┐   ┌──────────────────┐
│ visitVarStmt │   │ visitPrintStmt  │   │ visitBlockStmt   │
│ - evaluate() │   │ - evaluate()    │   │ - executeBlock() │
│ - define()   │   │ - println()     │   │   - new Environment │
└──────────────┘   └─────────────────┘   └──────────────────┘
                          │
                          ▼
              ┌─────────────────────┐
              │ evaluate(expr)      │
              │   → expr.accept()   │
              └──────────┬──────────┘
                         │
    ┌────────────────────┼────────────────────┐
    │                    │                    │
    ▼                    ▼                    ▼
┌─────────────┐  ┌──────────────┐    ┌───────────────────┐
│ visitBinary │  │ visitVariable│    │ visitLiteral      │
│ - eval L/R  │  │ - env.get()  │    │ - return value    │
│ - compute   │  │              │    │                   │
└─────────────┘  └──────────────┘    └───────────────────┘
                         │
                         ▼
              ┌─────────────────────┐
              │ Output / Side Effect│
              └─────────────────────┘
```

---

## Current Implementation Status

### ✅ Completed Features

| Component | Status | Details |
|-----------|--------|---------|
| Scanner (lexing) | ✅ Complete | All tokens, comments, keywords |
| Parser (expressions) | ✅ Complete | All operators with correct precedence |
| Parser (statements) | ✅ Complete | `var`, `print`, expression, block |
| AST: Expr nodes | ✅ Complete | Binary, Grouping, Literal, Unary, Variable, Assign |
| AST: Stmt nodes | ✅ Complete | Block, Class, Expression, Function, If, Print, Return, Var, While |
| Environment | ✅ Complete | Nested scopes, get/define/assign |
| Interpreter (expressions) | ✅ Complete | Literals, grouping, unary, binary, variable, assignment |
| Interpreter (statements) | ✅ Complete | `var`, `print`, expression, block |
| Error handling (compile-time) | ✅ Complete | Lexical and syntax errors |
| Error handling (runtime) | ✅ Complete | RuntimeError with location |

### 🔲 Pending Implementation

| Feature | Location | Notes |
|---------|----------|-------|
| Logical operators (and, or) | Parser + Interpreter | Short-circuit evaluation |
| Control flow (if) | `Interpreter.visitIfStmt()` | Evaluate condition, branch |
| Control flow (while) | `Interpreter.visitWhileStmt()` | Loop while truthy |
| Control flow (for) | Parser + Interpreter | Desugar to while |
| Functions | Parser + Interpreter | LoxFunction class, callables |
| Function calls | Parser + Interpreter | Call expression, argument binding |
| Classes | `Interpreter.visitClassStmt()` | LoxClass, instances |
| Return statements | `Interpreter.visitReturnStmt()` | Control flow exception |

---

## File Summary

| File | Lines | Purpose |
|------|-------|---------|
| `Lox.java` | 85 | Entry point, pipeline orchestration |
| `Scanner.java` | 218 | Lexical analysis |
| `Token.java` | 20 | Token data structure |
| `TokenType.java` | 23 | Token type enumeration |
| `Parser.java` | 266 | Syntax analysis, AST construction |
| `Expr.java` | 102 | Expression AST nodes |
| `Stmt.java` | 154 | Statement AST nodes |
| `Interpreter.java` | 216 | Tree-walk evaluation |
| `Environment.java` | 43 | Variable storage, nested scopes |
| `RuntimeError.java` | 11 | Runtime exception wrapper |
| `AstPrinter.java` | 122 | AST debugging utility |
| `GenerateAst.java` | 160 | AST code generation tool |

**Total:** ~1,414 lines of source code

---

## Notes on Architecture

### Design Patterns Used

1. **Visitor Pattern** - DOUBLE DISPATCH
   - `Expr.Visitor<R>` and `Stmt.Visitor<R>` interfaces
   - Each node implements `accept(Visitor<R>)`
   - Enables adding operations without modifying nodes

2. **Interpreter Pattern** - TREE WALK
   - AST nodes interpreted recursively
   - Each visitor method handles one node type

3. **Recursive Descent Parser** - PREDICTIVE PARSING
   - One method per grammar rule
   - Operator precedence via method call hierarchy

4. **Chain of Responsibility** - ENVIRONMENT LOOKUP
   - `Environment.get()` delegates to parent if not found
   - Natural implementation of lexical scoping

### Key Architectural Decisions

- **Tree-walk interpretation** (not bytecode compilation)
- **Dynamic typing** (type checks at runtime)
- **Lexical scoping** (environments chain to parents)
- **Garbage-collected** (JVM handles memory)
- **Single-pass** (scan → parse → interpret, no intermediate IR)
- **Eager evaluation** (expressions evaluated immediately)

---

**Document generated by analyzing Java source files in `/home/mohan/IdeaProjects/Jlox/src/main/java/com/craftinginterpreters/`**
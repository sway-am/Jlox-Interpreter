package com.craftinginterpreters.lox;

public class Token {
    final TokenType type;
    final String lexeme;
    final int line;
    final Object literal;

    public Token(TokenType type, String lexeme, Object literal, int line) {
        this.type = type;
        this.lexeme = lexeme;
        this.line = line;
        this.literal = literal;
    }

    public String to_string(){
        return type + " " + lexeme + " " + literal;
    }
}

package com.craftinginterpreters.lox;

import java.util.HashMap;
import java.util.Map;

public class Environment {
    final Environment enclosing;
    private final Map<String, Object> values = new HashMap<>();

    Environment() {this.enclosing = null;}

    Environment(Environment enclosing) {
        this.enclosing = enclosing;
    }

    Object get(Token name){
        if(values.containsKey(name.lexeme)){return values.get(name.lexeme);}
        if(enclosing != null) {return enclosing.get(name);}

        throw new RuntimeError(name,"Undefined variable '" + name.lexeme + "'.");
    }


    public void define(String lexeme, Object val) {
        values.put(lexeme, val);
    }

    void assign(Token name, Object val){
        if(values.containsKey(name.lexeme)){
            values.put(name.lexeme, val);
            return;
        }

        if(enclosing != null) {
            enclosing.assign(name, val);
            return;
        }

        throw new RuntimeError(name, "Undefined variable '" + name.lexeme + "'.");
    }

}

package com.craftinginterpreters.tool;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

public class GenerateAst {

    public static void main(String[] args) {

        try {
            List<String> types = Arrays.asList(
                    "Binary   : Expr left, Token operator, Expr right",
                    "Grouping : Expr expression",
                    "Literal  : Object value",
                    "Logical  : Expr left, Token operator, Expr right",
                    "Unary    : Token operator, Expr right",
                    "Variable : Token name",
                    "Assign   : Token name, Expr value"
            );

            defineAst(
                    "/home/mohan/IdeaProjects/Jlox/src/main/java/com/craftinginterpreters/lox",
                    "Expr",
                    types
            );

            defineAst("/home/mohan/IdeaProjects/Jlox/src/main/java/com/craftinginterpreters/lox",
                    "Stmt",
                    Arrays.asList(
                            "Expression : Expr expression",
                            "If   :   Expr condition, Stmt thenBranch, Stmt elseBranch",
                            "Print : Expr expression",
                            "Var  : Token name, Expr initializer",
                            "While : Expr condition, Stmt body"
                    ));

            System.out.println("AST generated successfully!");

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void defineAst(
            String outputDir,
            String baseName,
            List<String> types
    ) throws IOException {

        String path = outputDir + "/" + baseName + ".java";

        try (PrintWriter writer =
                     new PrintWriter(path, StandardCharsets.UTF_8)) {

            // Package
            writer.println("package com.craftinginterpreters.lox;");
            writer.println();

            // Base class
            writer.println("abstract class " + baseName + " {");
            defineVisitor(writer, baseName, types);
            writer.println();

            // Generate subclasses
            for (String type : types) {

                String[] parts = type.split(":");

                String className = parts[0].trim();
                String fields = parts[1].trim();

                defineType(
                        writer,
                        baseName,
                        className,
                        fields
                );
            }
            writer.println();
            writer.println(" abstract <R> R accept(Visitor<R> visitor);");
            writer.println("}");
        }
    }

    private static void defineVisitor(
            PrintWriter writer,
            String baseName,
            List<String> types
    ) {
        writer.println("    interface Visitor<R> {");

        for (String type : types) {
            String typeName = type.split(":")[0].trim();

            writer.println(
                    "        R visit" +
                            typeName +
                            baseName +
                            "(" +
                            typeName +
                            " " +
                            baseName.toLowerCase() +
                            ");"
            );
        }

        writer.println("    }");
    }

    private static void defineType(
            PrintWriter writer,
            String baseName,
            String className,
            String fieldList
    ) {

        // Class declaration
        writer.println("    static class " + className +
                " extends " + baseName + " {");

        // Constructor
        writer.println("        " + className +
                "(" + fieldList + ") {");

        // Assign fields
        String[] fields = fieldList.split(", ");

        for (String field : fields) {
            String name = field.split(" ")[1];

            writer.println(
                    "            this." + name +
                            " = " + name + ";"
            );
        }

        writer.println("        }");
        writer.println();

        writer.println();
        writer.println("        @Override");
        writer.println("        <R> R accept(Visitor<R> visitor) {");
        writer.println(
                "            return visitor.visit" +
                        className +
                        baseName +
                        "(this);"
        );
        writer.println("        }");


        // Fields
        for (String field : fields) {
            writer.println("        final " + field + ";");
        }

        writer.println("    }");
        writer.println();
    }
}
package com.manageengine.idmf.fw.util.expressionparser.lexer;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StreamTokenizer;
import java.util.List;

public class LexicalAnalyzer {
   private StreamTokenizer input;
   private List<String> allowedWordChars;

   public LexicalAnalyzer(InputStream in, List allowedWordChars) {
      Reader r = new BufferedReader(new InputStreamReader(in));
      this.input = new StreamTokenizer(r);
      this.input.resetSyntax();
      this.input.wordChars(48, 57);
      this.input.whitespaceChars(0, 32);
      this.input.whitespaceChars(10, 9);

      for (Operator operator : Operator.values()) {
         this.input.ordinaryChar(operator.getOperator());
      }

      this.allowedWordChars = allowedWordChars;
   }

   public LexicalAnalyzer(String expression, List allowedWordChars) {
      this(new ByteArrayInputStream(expression.getBytes()), allowedWordChars);
   }

   public LexicalAnalyzer(String expression) {
      this(new ByteArrayInputStream(expression.getBytes()), null);
   }

   public static LexicalAnalyzer getLexer(String expression, List allowedWordChars) {
      expression = expression.toUpperCase();

      for (Operator operator : Operator.values()) {
         expression = expression.replaceAll(operator.getOperatorName(), operator.getOperator() + "");
      }

      return new LexicalAnalyzer(expression, allowedWordChars);
   }

   public Symbol nextSymbol() {
      try {
         int token = this.input.nextToken();
         Symbol symbol;
         switch (token) {
            case -3:
               if (this.allowedWordChars != null && !this.allowedWordChars.contains(this.input.sval)) {
                  throw new IllegalArgumentException("Malformed Expression");
               }

               symbol = new Symbol(this.input.sval);
               break;
            case -1:
            case 10:
               symbol = null;
               break;
            default:
               symbol = new Symbol(Operator.getOperator((char)token));
         }

         return symbol;
      } catch (Exception var3) {
         throw new IllegalArgumentException(var3);
      }
   }

   @Override
   public String toString() {
      return this.input.toString();
   }
}

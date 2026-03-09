package com.manageengine.ads.fw.common.antlr.common.parser;

import java.util.ArrayList;
import java.util.List;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.misc.Utils;

public class SyntaxErrorListener extends BaseErrorListener {
   private final List<SyntaxError> syntaxErrors = new ArrayList<>();

   public List<SyntaxError> getSyntaxErrors() {
      return this.syntaxErrors;
   }

   public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
      this.syntaxErrors.add(new SyntaxError(recognizer, offendingSymbol, line, charPositionInLine, msg, e));
   }

   public String toString() {
      return Utils.join(this.syntaxErrors.iterator(), "\n");
   }
}

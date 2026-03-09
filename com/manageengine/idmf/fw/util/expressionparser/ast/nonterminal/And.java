package com.manageengine.idmf.fw.util.expressionparser.ast.nonterminal;

import com.manageengine.idmf.fw.util.expressionparser.ast.NonTerminal;
import com.manageengine.idmf.fw.util.expressionparser.lexer.Operator;

public class And extends NonTerminal {
   @Override
   public Operator getOperator() {
      return Operator.AND;
   }
}

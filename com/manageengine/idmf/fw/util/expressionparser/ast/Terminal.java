package com.manageengine.idmf.fw.util.expressionparser.ast;

public class Terminal extends Node {
   Object value;

   public Terminal(Object value) {
      this.value = value;
   }

   public Object getValue() {
      return this.value;
   }

   @Override
   public int getNodeType() {
      return 0;
   }
}

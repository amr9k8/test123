package com.manageengine.idmf.fw.util.expressionparser.ast;

public abstract class Node {
   protected Node parent;

   public abstract int getNodeType();

   public Node getParent() {
      return this.parent;
   }

   public void setParent(Node parent) {
      this.parent = parent;
   }
}

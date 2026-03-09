package com.manageengine.idmf.fw.util.expressionparser.ast;

import com.manageengine.idmf.fw.util.expressionparser.lexer.Operator;

public abstract class NonTerminal extends Node {
   protected Node leftChild;
   protected Node rightChild;

   public abstract Operator getOperator();

   @Override
   public int getNodeType() {
      return 1;
   }

   public void setLeftChild(Node leftChild) {
      this.leftChild = leftChild;
      if (leftChild != null) {
         leftChild.setParent(this);
      }
   }

   public void setRightChild(Node rightChild) {
      this.rightChild = rightChild;
      if (rightChild != null) {
         rightChild.setParent(this);
      }
   }

   public Node getLeftChild() {
      return this.leftChild;
   }

   public Node getRightChild() {
      return this.rightChild;
   }
}

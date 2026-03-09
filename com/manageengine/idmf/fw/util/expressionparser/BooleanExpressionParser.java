package com.manageengine.idmf.fw.util.expressionparser;

import com.manageengine.idmf.fw.error.IDMErrorCode;
import com.manageengine.idmf.fw.error.IDMException;
import com.manageengine.idmf.fw.util.expressionparser.ast.Node;
import com.manageengine.idmf.fw.util.expressionparser.ast.NonTerminal;
import com.manageengine.idmf.fw.util.expressionparser.ast.Terminal;
import com.manageengine.idmf.fw.util.expressionparser.lexer.LexicalAnalyzer;
import com.manageengine.idmf.fw.util.expressionparser.lexer.Operator;
import com.manageengine.idmf.fw.util.expressionparser.lexer.Symbol;

public class BooleanExpressionParser {
   private LexicalAnalyzer lexer;
   private Node root;
   private Symbol token;

   public BooleanExpressionParser(LexicalAnalyzer lexer) {
      this.lexer = lexer;
   }

   public Node build() {
      try {
         this.expression();
         if (this.token != null) {
            throw new RuntimeException("Expression Malformed");
         } else {
            return this.root;
         }
      } catch (Exception var2) {
         throw new IDMException(IDMErrorCode.INVALID_EXPRESSION);
      }
   }

   public String infix(String separator) {
      StringBuffer expression = new StringBuffer();
      this.inOrder(this.root, expression, separator);
      return expression.toString();
   }

   public String postfix(String separator) {
      StringBuffer expression = new StringBuffer();
      this.postOrder(this.root, expression, separator);
      return expression.toString();
   }

   private void inOrder(Node node, StringBuffer expression, String separator) {
      if (node != null) {
         if (node.getNodeType() == 0) {
            expression.append(((Terminal)node).getValue());
         } else {
            expression.append(Operator.OPEN_PARAN.getOperator());
            NonTerminal nonTerminal = (NonTerminal)node;
            if (nonTerminal.getOperator().isUnary()) {
               expression.append(nonTerminal.getOperator().getOperatorName());
               expression.append(separator);
               this.inOrder(nonTerminal.getLeftChild(), expression, separator);
            } else {
               this.inOrder(nonTerminal.getLeftChild(), expression, separator);
               expression.append(separator);
               expression.append(nonTerminal.getOperator().getOperatorName());
               expression.append(separator);
               this.inOrder(nonTerminal.getRightChild(), expression, separator);
            }

            expression.append(Operator.CLOSE_PARAN.getOperator());
         }
      }
   }

   private void postOrder(Node node, StringBuffer expression, String separator) {
      if (node != null) {
         if (node.getNodeType() == 0) {
            expression.append(((Terminal)node).getValue());
         } else {
            NonTerminal nonTerminal = (NonTerminal)node;
            this.postOrder(nonTerminal.getLeftChild(), expression, separator);
            this.postOrder(nonTerminal.getRightChild(), expression, separator);
            expression.append(nonTerminal.getOperator().getOperator());
         }

         expression.append(separator);
      }
   }

   private void expression() throws Exception {
      this.factor();

      while (this.token != null && !this.token.isOperand() && !this.token.getOperator().isUnary() && !this.token.getOperator().equals(Operator.CLOSE_PARAN)) {
         NonTerminal nonTerminal = this.token.getOperator().getOperatorInstance();
         nonTerminal.setLeftChild(this.root);
         this.root.setParent(nonTerminal);
         this.factor();
         nonTerminal.setRightChild(this.root);
         this.root.setParent(nonTerminal);
         this.root = nonTerminal;
      }
   }

   private void factor() throws Exception {
      this.token = this.lexer.nextSymbol();
      if (this.token.isOperand()) {
         this.root = new Terminal(this.token.getOperand());
         this.token = this.lexer.nextSymbol();
      } else if (this.token.getOperator().isUnary()) {
         NonTerminal nonTerminal = this.token.getOperator().getOperatorInstance();
         this.factor();
         nonTerminal.setLeftChild(this.root);
         this.root.setParent(nonTerminal);
         this.root = nonTerminal;
      } else {
         if (!this.token.getOperator().equals(Operator.OPEN_PARAN)) {
            throw new RuntimeException("Expression Malformed");
         }

         this.expression();
         this.token = this.lexer.nextSymbol();
      }
   }

   public void removeTerminal(Terminal terminalNode) {
      Terminal searchResult;
      while ((searchResult = this.searchTerminal(this.root, terminalNode.getValue())) != null) {
         NonTerminal parent = (NonTerminal)searchResult.getParent();
         if (parent == null) {
            this.root = null;
         } else {
            boolean isLeftChild = parent.getLeftChild().equals(searchResult);
            if (isLeftChild) {
               parent.getLeftChild().setParent(null);
               parent.setLeftChild(null);
            } else {
               parent.getRightChild().setParent(null);
               parent.setRightChild(null);
            }

            this.deleteNode(parent);
         }
      }
   }

   public boolean isTerminalExists(Object terminalValue) {
      return this.searchTerminal(this.root, terminalValue) != null;
   }

   private Terminal searchTerminal(Node node, Object terminalNodeValue) {
      if (node != null) {
         if (node.getNodeType() != 0) {
            NonTerminal nonTerminal = (NonTerminal)node;
            Terminal searchResult = this.searchTerminal(nonTerminal.getLeftChild(), terminalNodeValue);
            if (searchResult == null && !nonTerminal.getOperator().isUnary()) {
               searchResult = this.searchTerminal(nonTerminal.getRightChild(), terminalNodeValue);
            }

            return searchResult;
         }

         if (((Terminal)node).getValue().equals(terminalNodeValue)) {
            return (Terminal)node;
         }
      }

      return null;
   }

   private void deleteNode(NonTerminal node) {
      Node child = node.getLeftChild() != null ? node.getLeftChild() : node.getRightChild();
      NonTerminal parent = (NonTerminal)node.getParent();
      if (parent == null) {
         this.root = child;
         if (this.root != null) {
            this.root.setParent(null);
         }
      } else {
         if (child != null) {
            child.setParent(parent);
         }

         if (parent.getLeftChild().equals(node)) {
            parent.setLeftChild(child);
         } else {
            parent.setRightChild(child);
         }
      }

      node.setLeftChild(null);
      node.setRightChild(null);
      node.setParent(null);
      if (node.getOperator().isUnary() && parent != null) {
         this.deleteNode(parent);
      }
   }

   public boolean isTerminalEqual(Terminal terminal, Object value) {
      return terminal.getValue().equals(value);
   }

   public void addTerminal(Object terminalValue, Operator operator) throws Exception {
      NonTerminal nonTerminal = operator.getOperatorInstance();
      nonTerminal.setLeftChild(this.root);
      this.root.setParent(nonTerminal);
      nonTerminal.setRightChild(new Terminal(terminalValue));
      this.root.setParent(nonTerminal);
      this.root = nonTerminal;
   }
}

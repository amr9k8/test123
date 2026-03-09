package com.adventnet.db.migration.fkgraph;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Node {
   private String nodeName;
   private boolean isRootNode = Boolean.TRUE;
   private List<Node> childNodes = new ArrayList<>();
   private List<Node> parentNodes = new ArrayList<>();
   private int level = -1;

   public Node(String nodeName) {
      this.setNodeName(nodeName);
   }

   public String getNodeName() {
      return this.nodeName;
   }

   public void setNodeName(String nodeName) {
      this.nodeName = nodeName;
   }

   public boolean isRootNode() {
      return this.isRootNode;
   }

   private void setRootNode(boolean isRootNode) {
      this.isRootNode = isRootNode;
   }

   public void addParent(Node parentNode) {
      if (!this.parentNodes.contains(parentNode)) {
         this.setRootNode(false);
         this.parentNodes.add(parentNode);
      }
   }

   public void addChild(Node childNode) {
      if (!this.childNodes.contains(childNode)) {
         this.childNodes.add(childNode);
      }
   }

   public List<Node> getAllParentNodes() {
      return Collections.unmodifiableList(this.parentNodes);
   }

   public List<Node> getAllChildNodes() {
      return Collections.unmodifiableList(this.childNodes);
   }

   public boolean hasChild(Node childNode) {
      return this.isRootNode;
   }

   public boolean containsChild(Node childNode) {
      return this.getAllChildNodes().contains(childNode);
   }

   @Override
   public boolean equals(Object obj) {
      Node node = (Node)obj;
      return node == null ? Boolean.FALSE : node.getNodeName().equals(this.nodeName);
   }

   @Override
   public int hashCode() {
      return this.getNodeName().hashCode();
   }

   public int getLevel() {
      return this.level;
   }

   public void setLevel(int level) {
      if (this.level != -1 && this.level >= level) {
         if (this.level >= level) {
            return;
         }
      } else {
         this.level = level;
      }

      for (Node node : this.childNodes) {
         node.setLevel(this.getLevel() + 1);
      }
   }
}

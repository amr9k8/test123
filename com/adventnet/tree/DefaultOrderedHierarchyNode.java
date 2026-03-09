package com.adventnet.tree;

public class DefaultOrderedHierarchyNode extends DefaultHierarchyNode implements OrderedHierarchyNode {
   int nodeIndex;

   @Override
   public void setNodeIndex(int nodeIndex) {
      this.nodeIndex = nodeIndex;
   }

   @Override
   public int getNodeIndex() {
      return this.nodeIndex;
   }

   @Override
   public Object clone() {
      DefaultOrderedHierarchyNode dhn = (DefaultOrderedHierarchyNode)super.clone();
      dhn.nodeIndex = this.nodeIndex;
      return dhn;
   }
}

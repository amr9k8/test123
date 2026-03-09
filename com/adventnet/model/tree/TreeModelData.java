package com.adventnet.model.tree;

import com.adventnet.tree.HierarchyNode;
import java.util.Enumeration;

public class TreeModelData {
   public static String getString(HierarchyNode rootNode) {
      if (rootNode == null) {
         return "null-null";
      } else {
         StringBuffer buf = new StringBuffer();
         HierarchyNode dummy = null;
         buf = getString(buf, rootNode, dummy);
         return buf.toString();
      }
   }

   private static StringBuffer getString(StringBuffer buf, HierarchyNode hierarchyNode, HierarchyNode previous) {
      int level = hierarchyNode.getLevel();
      if (level == 0) {
         buf.append(hierarchyNode.toString()).append("\n");
      } else {
         if (previous != null && previous.getLevel() == level && !previous.isLeaf()) {
            append(buf, level, hierarchyNode, false);
         }

         append(buf, level, hierarchyNode, true);
      }

      HierarchyNode previousNode = null;
      Enumeration en = hierarchyNode.children();

      while (en.hasMoreElements()) {
         HierarchyNode childNode = (HierarchyNode)en.nextElement();
         buf = getString(buf, childNode, previousNode);
         previousNode = childNode;
      }

      return buf;
   }

   private static void append(StringBuffer buf, int level, HierarchyNode rNode, boolean flag) {
      for (int i = 0; i < level - 1; i++) {
         HierarchyNode ref = rNode;
         HierarchyNode refp = rNode;

         for (int j = 0; j < level - i; j++) {
            refp = ref;
            ref = (HierarchyNode)ref.getParent();
         }

         if (getChildAfter(ref, refp) != null) {
            buf.append("|  ");
         } else {
            buf.append("   ");
         }
      }

      if (flag) {
         buf.append("|___").append(rNode.toString()).append("\n");
      } else {
         buf.append("|").append("\n");
      }
   }

   private static HierarchyNode getChildAfter(HierarchyNode parentNode, HierarchyNode childNode) {
      if (childNode == null) {
         throw new IllegalArgumentException("argument is null");
      } else {
         int index = parentNode.getIndex(childNode);
         if (index == -1) {
            throw new IllegalArgumentException("node is not a child");
         } else {
            return index < parentNode.getChildCount() - 1 ? (HierarchyNode)parentNode.getChildAt(index + 1) : null;
         }
      }
   }
}

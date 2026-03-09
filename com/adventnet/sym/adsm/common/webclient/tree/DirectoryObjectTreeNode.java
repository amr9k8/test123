package com.adventnet.sym.adsm.common.webclient.tree;

import com.adventnet.sym.adsm.common.server.model.TreeObject;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Vector;
import javax.swing.tree.TreeNode;

public class DirectoryObjectTreeNode implements TreeNode {
   private TreeObject rootObject = null;
   private Vector childList = new Vector();
   private DirectoryObjectTreeNode parent = null;

   public DirectoryObjectTreeNode(TreeObject object, DirectoryObjectTreeNode parent) {
      this.rootObject = object;
      ArrayList list = this.rootObject.getChildObjectList();
      int size = list.size();

      for (int i = 0; i < size; i++) {
         TreeObject childObject = (TreeObject)list.get(i);
         this.childList.add(new DirectoryObjectTreeNode(childObject, this));
      }

      this.parent = parent;
   }

   @Override
   public Enumeration children() {
      return null;
   }

   @Override
   public boolean getAllowsChildren() {
      return true;
   }

   @Override
   public TreeNode getChildAt(int childIndex) {
      return (DirectoryObjectTreeNode)this.childList.get(childIndex);
   }

   @Override
   public int getChildCount() {
      return this.childList.size();
   }

   @Override
   public int getIndex(TreeNode node) {
      return 0;
   }

   @Override
   public TreeNode getParent() {
      return this.parent;
   }

   @Override
   public boolean isLeaf() {
      return this.rootObject.isLeaf();
   }

   public Object getUserObject() {
      return this.rootObject;
   }
}

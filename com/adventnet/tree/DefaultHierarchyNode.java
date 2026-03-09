package com.adventnet.tree;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.List;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.MutableTreeNode;

public class DefaultHierarchyNode extends DefaultMutableTreeNode implements HierarchyNode {
   private Row key;
   private Row parentKey;
   private long nodeID = -10L;
   private DataObject dataObject;
   private long[] rootPath = null;
   boolean accessible = true;

   public DefaultHierarchyNode() {
   }

   public DefaultHierarchyNode(DataObject dataObject) {
      this.setDataObject(dataObject);
   }

   @Override
   public void setNodeID(long nodeID) {
      this.nodeID = nodeID;
   }

   @Override
   public long[] getRootPath() {
      return this.rootPath;
   }

   @Override
   public void setRootPath(long[] rootPath) {
      this.rootPath = rootPath;
      if (rootPath != null && rootPath.length > 0) {
         this.nodeID = rootPath[rootPath.length - 1];
      }
   }

   @Override
   public Row getKey() {
      return this.key;
   }

   @Override
   public void setKey(Row key) {
      this.key = key;
   }

   @Override
   public Row getParentKey() {
      return this.parentKey;
   }

   @Override
   public void setParentKey(Row key) {
      this.parentKey = key;
   }

   @Override
   public long getNodeID() {
      return this.nodeID;
   }

   @Override
   public DataObject getDataObject() {
      return this.dataObject;
   }

   @Override
   public void setDataObject(DataObject dataObject) {
      this.dataObject = dataObject;
   }

   @Override
   public void add(MutableTreeNode node) {
      super.add(node);
      ((HierarchyNode)node).setParentKey(this.getKey());
   }

   @Override
   public String toString() {
      String keyString = "";

      for (int i = 0; i < this.getKey().getPKColumns().size(); i++) {
         String columnName = (String)this.getKey().getPKColumns().get(i);
         Object value = this.getKey().get(columnName);
         keyString = keyString + columnName + " = " + value + ",";
      }

      return this.rootPath != null
         ? "[" + this.key.getTableName() + " : " + keyString + " NODEID = " + this.getNodeID() + " ]"
         : "[" + this.key.getTableName() + " : " + keyString + " NODEID = " + this.getNodeID() + " ]";
   }

   @Override
   public boolean isAccessible() {
      return this.accessible;
   }

   @Override
   public void makeUnAccessible() {
      this.accessible = false;
   }

   @Override
   public Object clone() {
      DefaultHierarchyNode dhn = (DefaultHierarchyNode)super.clone();
      dhn.setKey(this.key);
      dhn.setParentKey(this.parentKey);
      dhn.nodeID = this.nodeID;
      dhn.dataObject = this.dataObject;
      dhn.rootPath = this.rootPath;

      for (int i = 0; i < this.getChildCount(); i++) {
         HierarchyNode childNode = (HierarchyNode)this.getChildAt(i);
         dhn.add((HierarchyNode)childNode.clone());
      }

      return dhn;
   }

   private List asList(long[] rootPath) {
      ArrayList list = new ArrayList();

      for (int i = 0; i < rootPath.length; i++) {
         list.add(new Long(rootPath[i]));
      }

      return list;
   }
}

package com.adventnet.tree;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import javax.swing.tree.MutableTreeNode;

public interface HierarchyNode extends MutableTreeNode, Cloneable {
   void setNodeID(long var1);

   long getNodeID();

   Row getKey();

   void setKey(Row var1);

   Row getParentKey();

   void setParentKey(Row var1);

   DataObject getDataObject();

   void setDataObject(DataObject var1);

   void add(MutableTreeNode var1);

   int getLevel();

   boolean isAccessible();

   void makeUnAccessible();

   @Override
   Object clone();

   long[] getRootPath();

   void setRootPath(long[] var1);
}

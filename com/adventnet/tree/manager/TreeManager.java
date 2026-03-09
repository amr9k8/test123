package com.adventnet.tree.manager;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.Row;
import com.adventnet.tree.HierarchyNode;
import com.adventnet.tree.TreeException;
import com.adventnet.tree.query.TreeQuery;
import java.util.List;
import java.util.Map;

public interface TreeManager {
   HierarchyNode addNode(Row var1, HierarchyNode var2) throws TreeException;

   HierarchyNode deleteNode(Row var1, Row var2) throws TreeException;

   HierarchyNode moveNode(Row var1, Row var2, Row var3) throws TreeException;

   HierarchyNode getNode(Row var1, Row var2, int var3) throws TreeException;

   HierarchyNode getNode(Row var1, Row var2) throws TreeException;

   HierarchyNode getNode(TreeQuery var1) throws TreeException;

   HierarchyNode getAncestors(Row var1, Row var2) throws TreeException;

   HierarchyNode getAncestors(Row var1, Row var2, int var3) throws TreeException;

   long[] getTreePath(Row var1, Row var2) throws TreeException;

   int levelOfElement(Row var1, Row var2) throws TreeException;

   Map getAncestors(Row var1, List var2) throws TreeException;

   SelectQuery getAncestorQuery(Row var1, Row var2) throws TreeException;
}

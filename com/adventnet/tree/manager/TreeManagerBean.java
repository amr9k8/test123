package com.adventnet.tree.manager;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.mfw.bean.Initializable;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.tree.HierarchyNode;
import com.adventnet.tree.TreeException;
import com.adventnet.tree.TreeManagerUtility;
import com.adventnet.tree.query.TreeQuery;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public class TreeManagerBean implements TreeManager, Initializable {
   String treeType;
   TreeManagerImpl localTreeManager;
   Logger logger = Logger.getLogger(this.getClass().getName());

   public void initialize(DataObject dobj) throws Exception {
      System.out.println("Test Print=Inside Intialize==" + dobj);
      Iterator properties = dobj.get("BeanProperties", "PROPERTY");
      Iterator values = dobj.get("BeanProperties", "VALUE");
      HashMap propertyMap = new HashMap();

      while (properties.hasNext() && values.hasNext()) {
         propertyMap.put(properties.next(), values.next());
      }

      System.out.println("Test Print=property Map==" + propertyMap);
      this.treeType = (String)propertyMap.get("TreeType");
      DataObject tdef = TreeManagerUtility.getTreeDefinition(this.treeType);
      this.localTreeManager = new TreeManagerImpl(tdef);
   }

   public void setTreeType(String treetype) {
      this.treeType = treetype;
   }

   public String getTreeType() {
      return this.treeType;
   }

   @Override
   public HierarchyNode addNode(Row treeIdentifier, HierarchyNode hierarchyNode) throws TreeException {
      try {
         return this.localTreeManager.addNode(treeIdentifier, hierarchyNode);
      } catch (TreeException var4) {
         throw var4;
      }
   }

   @Override
   public HierarchyNode deleteNode(Row treeIdentifier, Row startingParentKey) throws TreeException {
      try {
         return this.localTreeManager.deleteNode(treeIdentifier, startingParentKey);
      } catch (TreeException var4) {
         throw var4;
      }
   }

   @Override
   public HierarchyNode moveNode(Row treeIdentifier, Row key, Row newParentKey) throws TreeException {
      try {
         return this.localTreeManager.moveNode(treeIdentifier, key, newParentKey);
      } catch (TreeException var5) {
         throw var5;
      }
   }

   @Override
   public HierarchyNode getNode(Row treeIdentifier, Row key, int numberOfLevels) throws TreeException {
      try {
         return this.localTreeManager.getNode(treeIdentifier, key, numberOfLevels);
      } catch (TreeException var5) {
         throw var5;
      }
   }

   @Override
   public HierarchyNode getNode(Row treeIdentifier, Row key) throws TreeException {
      try {
         return this.localTreeManager.getNode(treeIdentifier, key);
      } catch (TreeException var4) {
         throw var4;
      }
   }

   @Override
   public HierarchyNode getNode(TreeQuery treeQuery) throws TreeException {
      try {
         return this.localTreeManager.getNode(treeQuery);
      } catch (TreeException var3) {
         throw var3;
      }
   }

   @Override
   public HierarchyNode getAncestors(Row treeIdentifier, Row key) throws TreeException {
      try {
         return this.localTreeManager.getAncestors(treeIdentifier, key);
      } catch (TreeException var4) {
         throw var4;
      }
   }

   @Override
   public HierarchyNode getAncestors(Row treeIdentifier, Row key, int level) throws TreeException {
      try {
         return this.localTreeManager.getAncestors(treeIdentifier, key, level);
      } catch (TreeException var5) {
         throw var5;
      }
   }

   @Override
   public long[] getTreePath(Row treeIdentifier, Row key) throws TreeException {
      try {
         return this.localTreeManager.getTreePath(treeIdentifier, key);
      } catch (TreeException var4) {
         throw var4;
      }
   }

   @Override
   public int levelOfElement(Row treeIdentifier, Row key) throws TreeException {
      return this.localTreeManager.levelOfElement(treeIdentifier, key);
   }

   @Override
   public Map getAncestors(Row treeIdentifier, List keyList) throws TreeException {
      return this.localTreeManager.getAncestors(treeIdentifier, keyList);
   }

   @Override
   public SelectQuery getAncestorQuery(Row treeIdentifier, Row key) throws TreeException {
      return this.localTreeManager.getAncestorQuery(treeIdentifier, key);
   }
}

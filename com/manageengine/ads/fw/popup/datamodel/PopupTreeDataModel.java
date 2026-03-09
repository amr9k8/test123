package com.manageengine.ads.fw.popup.datamodel;

import com.manageengine.ads.fw.tree.DirectoryObjectTreeModel;
import com.manageengine.ads.fw.tree.DirectoryObjectTreeNode;
import com.manageengine.ads.fw.tree.TreeObject;
import java.util.ArrayList;

public class PopupTreeDataModel extends DirectoryObjectTreeModel {
   private boolean showRootNode = false;
   private Integer isSingle;
   private ArrayList openNodes;

   public PopupTreeDataModel() {
      this.rootNode = null;
   }

   public PopupTreeDataModel(TreeObject object) {
      super(object);
   }

   @Override
   public void setData(TreeObject object) {
      this.rootNode = new DirectoryObjectTreeNode(object, null);
   }

   public void setIsSingleOrMultiple(Integer isSingle) {
      this.isSingle = isSingle;
   }

   public void setShowRootNode() {
      this.showRootNode = true;
   }

   public boolean getShowRootNode() {
      return this.showRootNode;
   }

   public void setOpenNodes(ArrayList openNodes) {
      this.openNodes = openNodes;
   }

   public ArrayList getOpenNodes() {
      return this.openNodes;
   }

   public Integer getIsSingleOrMultiple() {
      return this.isSingle;
   }
}

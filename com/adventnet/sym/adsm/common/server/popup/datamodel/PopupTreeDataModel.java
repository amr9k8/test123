package com.adventnet.sym.adsm.common.server.popup.datamodel;

import com.adventnet.sym.adsm.common.server.model.DirectoryObjectTreeModel;
import com.adventnet.sym.adsm.common.server.model.DirectoryObjectTreeNode;
import com.adventnet.sym.adsm.common.server.model.TreeObject;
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

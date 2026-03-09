package com.adventnet.webclient.components.tree;

public class SimpleTreeTag extends BaseTreeTag {
   protected void setOpenedNodes() {
      String requestedNode = this.getStateParameter("nodeClicked");
      if (requestedNode != null) {
         if (this.openedNodes.contains(requestedNode)) {
            this.openedNodes.remove(requestedNode);
         } else {
            this.openedNodes.add(requestedNode);
         }
      }
   }
}

package com.adventnet.webclient.components.tree;

public class SwipeTreeTag extends BaseTreeTag {
   protected void setOpenedNodes() {
      String requestedNode = this.request.getParameter("nodeClicked");
      String firstChild = this.request.getParameter("firstChild");
      if (requestedNode != null) {
         if (firstChild != null) {
            String previousOpenedNode = (String)this.session.getAttribute("PREVIOUS_NODE");
            if (previousOpenedNode != null) {
               this.openedNodes.remove(previousOpenedNode);
               if (previousOpenedNode.equals(requestedNode)) {
                  this.session.removeAttribute("PREVIOUS_NODE");
               } else {
                  this.openedNodes.add(requestedNode);
                  this.session.setAttribute("PREVIOUS_NODE", requestedNode);
               }
            } else {
               this.openedNodes.add(requestedNode);
               this.session.setAttribute("PREVIOUS_NODE", requestedNode);
            }
         } else if (this.openedNodes.contains(requestedNode)) {
            this.openedNodes.remove(requestedNode);
         } else {
            this.openedNodes.add(requestedNode);
         }
      }
   }

   protected void setAttributes(TreeNodeRenderer nodeRenderer) {
      super.setAttributes(nodeRenderer);
      String nodeID = nodeRenderer.getID();
      if (this.levels.containsKey(nodeID)) {
         String level = (String)this.levels.get(nodeID);
         if (level.equals("1")) {
            this.pageContext.setAttribute("URL-PARAM", "firstChild");
         } else {
            this.pageContext.removeAttribute("URL-PARAM");
         }
      }
   }
}

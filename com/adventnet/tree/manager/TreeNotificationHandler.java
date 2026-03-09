package com.adventnet.tree.manager;

import com.adventnet.mfw.message.Messenger;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.tree.HierarchyNode;
import com.adventnet.tree.TreeException;
import com.adventnet.tree.TreeManagerUtility;
import com.adventnet.tree.TreeNodeNotificationInfo;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TreeNotificationHandler {
   private String treeNotificationTopicName = "topic/TreeNotificationTopic";
   Logger logger = Logger.getLogger(this.getClass().getName());

   public TreeNotificationHandler() throws TreeException {
   }

   public void sendTreeNodeNotification(int operation, long[] newPath, long[] oldPath, HierarchyNode hierarchyNode, Row treeIdentifier, DataObject tdef) {
      this.sendTreeNodeNotification(operation, newPath, oldPath, hierarchyNode, treeIdentifier, tdef, -5L);
   }

   public void sendTreeNodeNotification(
      int operation, long[] newPath, long[] oldPath, HierarchyNode hierarchyNode, Row treeIdentifier, DataObject tdef, long oldNodeID
   ) {
      try {
         TreeNodeNotificationInfo treeNodeNotificationInfo = null;
         treeNodeNotificationInfo = new TreeNodeNotificationInfo(
            operation, newPath, oldPath, hierarchyNode, treeIdentifier, TreeManagerUtility.getTreeType(tdef)
         );
         treeNodeNotificationInfo.setOldNodeID(oldNodeID);
         Messenger.publish(this.treeNotificationTopicName, treeNodeNotificationInfo);
      } catch (Exception var10) {
         this.logger.log(Level.SEVERE, "cannot send notifications", (Throwable)var10);
      }
   }

   public void cleanup() throws Exception {
      this.logger.info(" treeNotificationTopicPublisher has been closed");
   }
}

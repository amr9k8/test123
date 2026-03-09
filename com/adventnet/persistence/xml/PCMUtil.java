package com.adventnet.persistence.xml;

import com.adventnet.persistence.DataAccessException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

class PCMUtil {
   private String fileName;
   private HashMap tNamePcmMap;
   private HashMap bdfkChildVsParent = new HashMap();
   private ArrayList overLapParents = new ArrayList();
   private ArrayList disjointHandledTables = new ArrayList();
   private static final String CLASS_NAME = PCMUtil.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);

   PCMUtil(String fileName, HashMap tNamePcmMap) {
      this.fileName = fileName;
      this.tNamePcmMap = tNamePcmMap;
   }

   void addToRoot(ParentChildrenMap pcm) {
      LOGGER.entering(CLASS_NAME, "addToRoot", pcm);
      ParentChildrenMap rootPcm = (ParentChildrenMap)this.tNamePcmMap.get(this.fileName);
      pcm.addParentElementName(this.fileName);
      rootPcm.addChildPCM(pcm);
      this.tNamePcmMap.put(pcm.getElementName(), pcm);
      if (pcm.isGroupingTag()) {
         ParentChildrenMap childPcm = (ParentChildrenMap)pcm.getChildPCMs().get(0);
         this.tNamePcmMap.put(childPcm.getElementName(), childPcm);
      }

      LOGGER.exiting(CLASS_NAME, "addToRoot", this.tNamePcmMap);
   }

   void addToParent(ParentChildrenMap pcm) {
      LOGGER.entering(CLASS_NAME, "addToParent", pcm);
      List list = pcm.getParentElementNames();
      String parentElementName = (String)list.get(list.size() - 1);
      ParentChildrenMap parentPcm = (ParentChildrenMap)this.tNamePcmMap.get(parentElementName);
      LOGGER.log(Level.FINEST, "ParentPcm:{0}", parentPcm);
      parentPcm.addChildPCM(pcm);
      this.tNamePcmMap.put(pcm.getElementName(), pcm);
      if (pcm.isGroupingTag()) {
         ParentChildrenMap childPcm = (ParentChildrenMap)pcm.getChildPCMs().get(0);
         this.tNamePcmMap.put(childPcm.getElementName(), childPcm);
      }

      LOGGER.exiting(CLASS_NAME, "addToParent", this.tNamePcmMap);
   }

   void swapParentChild(ParentChildrenMap pcm) throws DataAccessException {
      LOGGER.entering(CLASS_NAME, "swapParentChild", pcm);
      List list = pcm.getParentElementNames();
      String parentElementName = (String)list.get(list.size() - 1);
      if (this.overLapParents.contains(parentElementName)) {
         pcm.setUseCaseType(2);
         this.addToParent(pcm);
         LOGGER.exiting(CLASS_NAME, "swapParentChild", pcm);
      } else {
         ParentChildrenMap parentPcm = (ParentChildrenMap)this.tNamePcmMap.get(parentElementName);
         LOGGER.log(Level.FINEST, "ParentPCM:{0}", parentPcm);
         if (this.bdfkChildVsParent.containsValue(parentElementName)) {
            LOGGER.log(Level.FINEST, "Already a slave table with bdfk exists for the master table {0}.", parentElementName);
            HashMap tables = new HashMap();
            tables.put("parentTableName", parentElementName);
            tables.put("tableName", pcm.getElementName());
            Iterator keyIterator = this.bdfkChildVsParent.keySet().iterator();
            String bdfkTableName = null;

            while (keyIterator.hasNext()) {
               String childTableName = (String)keyIterator.next();
               if (this.bdfkChildVsParent.get(childTableName).equals(parentElementName)) {
                  LOGGER.log(Level.FINEST, "{0} refers to the master table {1} with bdfk set to true.", new Object[]{childTableName, parentElementName});
                  tables.put("childTableName", childTableName);
               }
            }

            this.overLapParents.add(parentElementName);
            this.handleOverLap(tables);
            pcm.setUseCaseType(2);
            this.addToParent(pcm);
            LOGGER.exiting(CLASS_NAME, "swapParentChild", this.tNamePcmMap);
         } else {
            this.bdfkChildVsParent.put(pcm.getElementName(), parentElementName);
            list = parentPcm.getParentElementNames();
            String pparentElementName = (String)list.get(list.size() - 1);
            ParentChildrenMap pparentPcm = (ParentChildrenMap)this.tNamePcmMap.get(pparentElementName);
            pparentPcm.removeChildPCM(parentPcm);
            parentPcm.removeParentElementName(pparentPcm.getElementName());
            parentPcm.addParentElementName(pcm.getElementName());
            pcm.addChildPCM(parentPcm);
            pcm.removeParentElementName(parentPcm.getElementName());
            pcm.addParentElementName(pparentPcm.getElementName());
            if (pparentPcm.getElementName().equals(this.fileName)) {
               pcm.setUseCaseType(1);
            }

            parentPcm.setUseCaseType(2);
            pparentPcm.addChildPCM(pcm);
            this.tNamePcmMap.put(pcm.getElementName(), pcm);
            LOGGER.exiting(CLASS_NAME, "swapParentChild", this.tNamePcmMap);
         }
      }
   }

   void handleOverLap(HashMap tables) {
      LOGGER.entering(CLASS_NAME, "handleOverLap", tables);
      String childTableName = (String)tables.get("childTableName");
      String parentTableName = (String)tables.get("parentTableName");
      ParentChildrenMap parentPcm = (ParentChildrenMap)this.tNamePcmMap.get(parentTableName);
      ParentChildrenMap childPcm = (ParentChildrenMap)this.tNamePcmMap.get(childTableName);
      LOGGER.log(Level.FINEST, "ParentPcm:{0}", parentPcm);
      LOGGER.log(Level.FINEST, "ChildPcm:{0}", childPcm);
      parentPcm.removeParentElementName(childTableName);
      childPcm.removeChildPCM(parentPcm);
      String superTableName = (String)childPcm.getParentElementNames().get(0);
      childPcm.removeParentElementName(superTableName);
      childPcm.addParentElementName(parentTableName);
      childPcm.setUseCaseType(2);
      parentPcm.addChildPCM(childPcm);
      ParentChildrenMap superPcm = (ParentChildrenMap)this.tNamePcmMap.get(superTableName);
      superPcm.removeChildPCM(childPcm);
      superPcm.addChildPCM(parentPcm);
      parentPcm.addParentElementName(superTableName);
      if (superTableName.equals(this.fileName)) {
         parentPcm.setUseCaseType(1);
      }

      LOGGER.exiting(CLASS_NAME, "handleOverLap");
   }
}

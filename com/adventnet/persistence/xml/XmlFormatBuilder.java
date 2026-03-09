package com.adventnet.persistence.xml;

import com.adventnet.persistence.PersistenceUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

class XmlFormatBuilder {
   private static final String CLASS_NAME = XmlFormatBuilder.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);
   private HashMap tNamePcmMap = new HashMap();
   private boolean swap_parent_child;

   XmlFormatBuilder(boolean swap_parent) {
      this.swap_parent_child = swap_parent;
   }

   ParentChildrenMap createFormat(List tableNames, String fileName) throws Exception {
      LOGGER.entering(CLASS_NAME, "createFormat", new Object[]{tableNames, fileName});
      ParentChildrenMap rootPcm = new ParentChildrenMap();
      rootPcm.setElementName(fileName);
      this.tNamePcmMap.put(fileName, rootPcm);
      XmlUseCaseResolver resolver = new XmlUseCaseResolver(tableNames, this.swap_parent_child);
      PCMUtil pcmutil = new PCMUtil(fileName, this.tNamePcmMap);

      for (String tableName : tableNames) {
         ParentChildrenMap pcm = new ParentChildrenMap();
         pcm.setElementName(tableName);
         pcm = resolver.resolveUseCase(pcm);
         LOGGER.log(Level.FINEST, "ParentChildrenMap after resolving the UseCaseType:{0}", pcm);
         switch (pcm.getUseCaseType()) {
            case 1:
               pcmutil.addToRoot(pcm);
               break;
            case 2:
               pcmutil.addToParent(pcm);
               break;
            case 3:
               pcmutil.swapParentChild(pcm);
         }

         LOGGER.log(Level.FINEST, "TableName Vs ParentChildrenMap:{0}", this.tNamePcmMap);
      }

      this.handleOrderOfChilds(rootPcm);
      LOGGER.exiting(CLASS_NAME, "createFormat", rootPcm);
      return rootPcm;
   }

   private void handleOrderOfChilds(ParentChildrenMap rootPcm) throws Exception {
      List firstLevelPcms = rootPcm.getChildPCMs();
      if (firstLevelPcms != null) {
         for (ParentChildrenMap pcm : firstLevelPcms) {
            List childPcms = pcm.getChildPCMs();
            this.handleOrderOfChilds(pcm, childPcms);
         }
      }
   }

   private void handleOrderOfChilds(ParentChildrenMap parentPcm, List childPcms) throws Exception {
      if (childPcms != null) {
         HashMap groupingTagPcms = new HashMap();
         Iterator childIterator = childPcms.iterator();
         ArrayList tableNames = new ArrayList();

         while (childIterator.hasNext()) {
            ParentChildrenMap pcm = (ParentChildrenMap)childIterator.next();
            if (pcm.isGroupingTag()) {
               ParentChildrenMap childPcm = (ParentChildrenMap)pcm.getChildPCMs().get(0);
               tableNames.add(childPcm.getElementName());
               groupingTagPcms.put(childPcm.getElementName(), pcm);
            } else {
               tableNames.add(pcm.getElementName());
            }
         }

         tableNames = (ArrayList)PersistenceUtil.sortTables(tableNames);
         parentPcm.removeAllChildPCMs();

         for (String tableName : tableNames) {
            ParentChildrenMap pcm = (ParentChildrenMap)this.tNamePcmMap.get(tableName);
            if (groupingTagPcms.containsKey(tableName)) {
               parentPcm.addChildPCM((ParentChildrenMap)groupingTagPcms.get(tableName));
            } else {
               parentPcm.addChildPCM(pcm);
            }
         }

         for (String tableNamex : tableNames) {
            ParentChildrenMap pcm = (ParentChildrenMap)this.tNamePcmMap.get(tableNamex);
            this.handleOrderOfChilds(pcm, pcm.getChildPCMs());
         }
      }
   }
}

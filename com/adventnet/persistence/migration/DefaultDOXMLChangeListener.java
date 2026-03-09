package com.adventnet.persistence.migration;

import com.adventnet.persistence.DataObject;

public class DefaultDOXMLChangeListener implements DOXMLChangeListener {
   @Override
   public boolean preInvoke(String xmlFileName, XmlChangeNotifyObject doXmlChangeNotifyObject) throws Exception {
      return true;
   }

   @Override
   public void postInvoke(String xmlFileName, DataObject dataObject) throws Exception {
   }

   @Override
   public int getPreference(String fileToBeUpdated) {
      return 2;
   }

   @Override
   public boolean skipXML(String fileToBeUpdated) throws Exception {
      return fileToBeUpdated.contains("conf/Persistence/error-codes.xml");
   }
}

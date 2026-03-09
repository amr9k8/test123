package com.adventnet.persistence.migration;

import com.adventnet.persistence.DataObject;

public class DoXmlChangeNotifyObject implements XmlChangeNotifyObject {
   private DataObject existingXMLDO = null;
   private DataObject latestXMLDO = null;
   private DataObject xmlDiffDO = null;

   @Override
   public void setExistingXMLDO(DataObject exisDO) {
      this.existingXMLDO = exisDO;
   }

   @Override
   public void setLatestXMLDO(DataObject latestDO) {
      this.latestXMLDO = latestDO;
   }

   @Override
   public void setXMLDiffDO(DataObject xmlDifDO) {
      this.xmlDiffDO = xmlDifDO;
   }

   @Override
   public DataObject getExistingXMLDO() {
      return this.existingXMLDO;
   }

   @Override
   public DataObject getLatestXMLDO() {
      return this.latestXMLDO;
   }

   @Override
   public DataObject getXMLDiffDO() {
      return this.xmlDiffDO;
   }
}

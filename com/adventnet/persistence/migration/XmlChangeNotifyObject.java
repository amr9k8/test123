package com.adventnet.persistence.migration;

import com.adventnet.persistence.DataObject;

public interface XmlChangeNotifyObject {
   void setExistingXMLDO(DataObject var1);

   void setLatestXMLDO(DataObject var1);

   void setXMLDiffDO(DataObject var1);

   DataObject getExistingXMLDO();

   DataObject getLatestXMLDO();

   DataObject getXMLDiffDO();
}

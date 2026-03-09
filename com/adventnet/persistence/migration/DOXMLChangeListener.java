package com.adventnet.persistence.migration;

import com.adventnet.persistence.DataObject;

public interface DOXMLChangeListener {
   int OVER_WRITE = 1;
   int IGNORE = 2;

   boolean preInvoke(String var1, XmlChangeNotifyObject var2) throws Exception;

   void postInvoke(String var1, DataObject var2) throws Exception;

   int getPreference(String var1);

   boolean skipXML(String var1) throws Exception;
}

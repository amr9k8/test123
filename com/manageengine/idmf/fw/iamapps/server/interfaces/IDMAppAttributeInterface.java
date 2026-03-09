package com.manageengine.idmf.fw.iamapps.server.interfaces;

import com.adventnet.ds.query.Criteria;
import org.json.JSONObject;

public interface IDMAppAttributeInterface {
   String getDirectoryTagName();

   Long getDirectoryTypeId();

   JSONObject getDefReqSAMLRespAttributes();

   JSONObject getAttributesList();

   JSONObject getAttributesList(String var1, String var2);

   JSONObject getAttributesList(Criteria var1);

   JSONObject getAttributeProps(Long var1);

   Long getAttributeId(String var1);

   Object getAttributeProperty(Long var1, String var2);

   void addAttribute(JSONObject var1);

   void updateAttribute(Long var1, JSONObject var2);

   void deleteAttribute(Long var1);
}

package com.manageengine.idmf.fw.directory.ad;

import com.manageengine.idmf.fw.directory.IDMAbstractDirectoryImpl;
import org.json.JSONObject;

public class IDMBaseActiveDirectoryImpl extends IDMAbstractDirectoryImpl {
   @Override
   public boolean isDirectoryUser(String loginName) {
      return false;
   }

   @Override
   public JSONObject getDirectoryUser(String loginName, Long directoryId) {
      return null;
   }

   @Override
   public JSONObject getDirectoryUser(Long userId) {
      return null;
   }

   @Override
   public void fillSCIMUserProps(JSONObject userProps, String loginName, Long directoryId) {
   }
}

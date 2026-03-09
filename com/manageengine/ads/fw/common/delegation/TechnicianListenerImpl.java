package com.manageengine.ads.fw.common.delegation;

import org.json.JSONObject;

public class TechnicianListenerImpl implements TechnicianListener {
   @Override
   public boolean preInvokeForAdd(JSONObject params) throws Exception {
      return true;
   }

   @Override
   public boolean preInvokeForModify(JSONObject params) throws Exception {
      return true;
   }

   @Override
   public boolean preInvokeForDelete(JSONObject params) throws Exception {
      return true;
   }

   @Override
   public void postInvokeForAdd(JSONObject params) {
   }

   @Override
   public void postInvokeForModify(JSONObject params) {
   }

   @Override
   public void postInvokeForDelete(JSONObject params) {
   }
}

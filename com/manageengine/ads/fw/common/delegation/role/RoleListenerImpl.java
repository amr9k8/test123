package com.manageengine.ads.fw.common.delegation.role;

import org.json.JSONObject;

public class RoleListenerImpl implements RoleListener {
   @Override
   public boolean preInvokeForCreate(JSONObject roleDetails) throws Exception {
      return true;
   }

   @Override
   public void postInvokeForCreate(JSONObject roleDetails) {
   }

   @Override
   public boolean preInvokeForModify(JSONObject roleDetails) throws Exception {
      return true;
   }

   @Override
   public void postInvokeForModify(JSONObject roleDetails) {
   }

   @Override
   public boolean preInvokeForDelete(JSONObject roleDetails) throws Exception {
      return true;
   }

   @Override
   public void postInvokeForDelete(JSONObject roleDetails) {
   }

   @Override
   public boolean preInvokeForCopy(JSONObject roleDetails) throws Exception {
      return true;
   }

   @Override
   public void postInvokeForCopy(JSONObject roleDetails) {
   }
}

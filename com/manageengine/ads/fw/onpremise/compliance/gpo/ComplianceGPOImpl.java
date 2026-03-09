package com.manageengine.ads.fw.onpremise.compliance.gpo;

import com.manageengine.adk.fw.onpremise.jni.modules.libpolicyhandler.PolicyHandlerJNI;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceGPOAdapter;
import org.json.JSONObject;

public class ComplianceGPOImpl implements ComplianceGPOAdapter {
   @Override
   public JSONObject execute(JSONObject reqJSON) {
      return new PolicyHandlerJNI().configureGPOAuditPolicies(reqJSON);
   }
}

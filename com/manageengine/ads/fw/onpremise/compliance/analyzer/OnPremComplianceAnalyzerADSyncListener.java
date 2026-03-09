package com.manageengine.ads.fw.onpremise.compliance.analyzer;

import com.manageengine.ads.fw.common.compliance.common.ComplianceUtil;
import com.manageengine.ads.fw.onpremise.adsync.OnPremADSyncListener;
import java.util.ArrayList;

public class OnPremComplianceAnalyzerADSyncListener extends OnPremADSyncListener {
   @Override
   public String initialize(String objectType, boolean isFullSync, String searchString, ArrayList objectAttrib, String baseDN) {
      String tempString = ComplianceUtil.getSearchString(objectType, searchString, baseDN);
      String parentInitializeString = super.initialize(objectType, isFullSync, searchString, objectAttrib, baseDN);
      return tempString == null ? parentInitializeString : tempString;
   }
}

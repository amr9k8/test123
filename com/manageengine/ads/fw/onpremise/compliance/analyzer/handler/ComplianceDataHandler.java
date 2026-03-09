package com.manageengine.ads.fw.onpremise.compliance.analyzer.handler;

import com.adventnet.persistence.DataAccessException;
import org.json.JSONObject;

public interface ComplianceDataHandler extends com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceDataHandler {
   JSONObject getRuleAnalyzerData(JSONObject var1);

   JSONObject runAnalysis(JSONObject var1);

   JSONObject updateComplianceScheduleHistory(JSONObject var1) throws DataAccessException;

   JSONObject getRiskPostureRedirectionParams();
}

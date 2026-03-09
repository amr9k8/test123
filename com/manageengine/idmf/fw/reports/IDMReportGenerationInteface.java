package com.manageengine.idmf.fw.reports;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import org.json.JSONObject;

public interface IDMReportGenerationInteface {
   Criteria getCustomCriteria(Row var1, JSONObject var2);

   void getCustomResponseParse(JSONObject var1, String var2, String var3);

   Object getCustomSubjectAttributes(String var1, String var2);

   Column getFunctionForColumn(JSONObject var1);
}

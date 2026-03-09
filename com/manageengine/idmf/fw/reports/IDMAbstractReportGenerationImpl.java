package com.manageengine.idmf.fw.reports;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMAbstractReportGenerationImpl implements IDMReportGenerationInteface {
   private static final Logger LOGGER = Logger.getLogger(IDMAbstractReportGenerationImpl.class.getName());

   @Override
   public Criteria getCustomCriteria(Row r, JSONObject criteria) {
      return null;
   }

   @Override
   public void getCustomResponseParse(JSONObject rowDetails, String columnName, String mode) {
   }

   @Override
   public Object getCustomSubjectAttributes(String columnName, String columnValue) {
      return null;
   }

   @Override
   public Column getFunctionForColumn(JSONObject params) {
      return null;
   }
}

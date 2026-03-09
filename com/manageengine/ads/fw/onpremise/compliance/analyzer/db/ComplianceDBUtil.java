package com.manageengine.ads.fw.onpremise.compliance.analyzer.db;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;

public class ComplianceDBUtil extends com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil {
   public static Row getComplianceAnalyzerSchedulerRow(String scheduleName) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwComplianceRuleSchedules"));
      Criteria criteria = new Criteria(Column.getColumn("FwComplianceRuleSchedules", "SCHEDULE_NAME"), scheduleName, 0);
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.setCriteria(criteria);
      return CommonUtil.getPersistence().get(selectQuery).getFirstRow("FwComplianceRuleSchedules");
   }
}

package com.manageengine.ads.fw.common.reports.adapter;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;

public interface ReportsConsumerAdapter {
   void modifyReportsQueryToGetCriteria(SelectQuery var1);

   Object modifyReportCriteria(DataObject var1, Row var2, Object var3) throws Exception;
}

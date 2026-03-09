package com.manageengine.ads.fw.common.adsync.querygenerator;

import com.adventnet.ds.query.Criteria;
import java.sql.SQLException;
import java.util.List;

public interface QueryGenerator {
   String loadDataQuery(String var1, String var2, String var3, String var4, String var5, String var6, String var7) throws SQLException;

   String getUpdateQuery(String var1, String var2, List<String> var3, List<String> var4, List<String> var5, Criteria var6) throws Exception;

   String getInsertQuery(String var1, String var2, List<String> var3, String var4, Criteria var5) throws Exception;

   String getDBNullValue();

   String getEscapedString(Object var1);

   String getMDCUpdateQuery(String var1, String var2, List<String> var3, String var4, Criteria var5) throws Exception;

   void dumpDatainTable(String var1, String var2) throws Exception;

   String getFieldDelimiter() throws Exception;

   String getFileEncoding();
}

package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.ResultSetMetaDataAdapter;
import com.adventnet.db.adapter.TypeTransformer;
import java.sql.ResultSetMetaData;

public class MysqlResultSetMetaDataAdapter extends ResultSetMetaDataAdapter {
   public MysqlResultSetMetaDataAdapter(ResultSetMetaData rsmd, TypeTransformer transformer) {
      super(rsmd, transformer);
   }
}

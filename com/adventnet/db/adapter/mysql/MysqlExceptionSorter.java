package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.BaseExceptionSorter;
import java.io.Serializable;
import java.sql.SQLException;
import java.util.logging.Logger;

public class MysqlExceptionSorter extends BaseExceptionSorter implements Serializable {
   private static Logger logger = Logger.getLogger(MysqlExceptionSorter.class.getName());

   @Override
   public boolean isDBAlive(SQLException e) {
      return super.isDBAlive(e);
   }
}

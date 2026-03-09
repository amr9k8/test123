package com.adventnet.rss.core;

import java.sql.Connection;
import java.sql.SQLException;

public interface DBConnectionListener {
   Connection getConnection() throws SQLException;
}

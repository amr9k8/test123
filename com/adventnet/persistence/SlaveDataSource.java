package com.adventnet.persistence;

import com.adventnet.mfw.bean.Initializable;
import java.sql.Connection;

public interface SlaveDataSource extends Initializable {
   Connection getConnection() throws Exception;
}

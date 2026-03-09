package com.manageengine.ads.fw.onpremise.scheduler.config;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.response.BaseStatusCode;

public interface Schedule {
   String getScheduleExecutor();

   Object getScheduleId();

   Row getConfigRow() throws BaseStatusCode;

   DataObject createSchedule() throws DataAccessException, BaseStatusCode;

   void addDependentDO(DataObject var1);

   DataObject getDataObject() throws DataAccessException, BaseStatusCode;
}

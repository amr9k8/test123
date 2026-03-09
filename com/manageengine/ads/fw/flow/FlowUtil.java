package com.manageengine.ads.fw.flow;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.adventnet.taskengine.util.CalendarRowConfig;
import com.adventnet.taskengine.util.CalendarRowConfig.ScheduleType;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.lang.reflect.Constructor;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class FlowUtil {
   public static HashMap<Integer, HashMap> flowObjectTypeMap = null;

   public static void initFlowObjects() throws DataAccessException {
      DataObject dObj = CommonUtil.getPersistenceLite().get("ADSFlowObjectTypes", (Criteria)null);
      if (dObj.isEmpty()) {
         throw new NullPointerException("ads.flow.no_objects_found");
      } else {
         Iterator<Row> rows = dObj.getRows("ADSFlowObjectTypes");
         flowObjectTypeMap = new HashMap<>();

         while (rows.hasNext()) {
            Row o = rows.next();
            HashMap details = new HashMap();
            details.put("FLOW_OBJECT_CLASS", o.get("FLOW_OBJECT_CLASS"));
            details.put("FLOW_OBJECT_TYPE_NAME", o.get("FLOW_OBJECT_TYPE_NAME"));
            details.put("FLOW_OBJECT_COMPONENT", o.get("FLOW_OBJECT_COMPONENT"));
            details.put("SOURCE_NODES", o.get("SOURCE_NODES"));
            details.put("TARGET_NODES", o.get("TARGET_NODES"));
            details.put("FLOW_OBJECT_STYLE_CLASS", o.get("FLOW_OBJECT_STYLE_CLASS"));
            flowObjectTypeMap.put((Integer)o.get("FLOW_OBJECT_TYPE"), details);
         }
      }
   }

   public static HashMap<Integer, HashMap> getFlowObjectTypeMap() throws DataAccessException {
      if (flowObjectTypeMap == null) {
         initFlowObjects();
      }

      return flowObjectTypeMap;
   }

   public static String getFlowObjectClass(Integer type) throws DataAccessException {
      if (flowObjectTypeMap == null) {
         initFlowObjects();
      }

      return (String)flowObjectTypeMap.get(type).get("FLOW_OBJECT_CLASS");
   }

   public static Flow getFlowById(Long flowId) throws Exception {
      DataObject dObj = getFlowDataObject(flowId);
      Flow flow = null;
      if (!dObj.isEmpty()) {
         SortColumn sortColumn = new SortColumn(Column.getColumn("ADSFlowObjects", "FLOW_OBJECT_ID"), true);
         dObj.sortRows("ADSFlowObjects", new SortColumn[]{sortColumn});
         Row r = dObj.getFirstRow("ADSFlowDetails");
         flow = new Flow((Long)r.get("FLOW_ID"), (String)r.get("FLOW_NAME"));
         Iterator<Row> objects = dObj.getRows("ADSFlowObjects");

         while (objects.hasNext()) {
            Row fO = objects.next();
            FlowObject flowObject = null;
            Criteria tCrit = new Criteria(Column.getColumn("ADSFlowObjectData", "UNIQUE_FLOW_OBJECT_ID"), fO.get("UNIQUE_FLOW_OBJECT_ID"), 0);
            Iterator<Row> data = dObj.getRows("ADSFlowObjectData", tCrit);
            JSONObject fData = new JSONObject();

            while (data.hasNext()) {
               Row dataR = data.next();
               fData.put((String)dataR.get("PROPERTY_NAME"), dataR.get("PROPERTY_VALUE"));
            }

            if (FlowObjectType.FLOW_CONDITION.getFlowObjectType() == (Integer)fO.get("FLOW_OBJECT_TYPE")) {
               flowObject = new FlowCondition((Long)fO.get("UNIQUE_FLOW_OBJECT_ID"), (String)fO.get("FLOW_OBJECT_NAME"));
            } else if (FlowObjectType.FLOW_TIMER.getFlowObjectType() == (Integer)fO.get("FLOW_OBJECT_TYPE")) {
               Long timerValue = fData.getLong("TIMER_VALUE");
               String unit = fData.optString("FREQUENCY", null);
               flowObject = new FlowTimer((Long)fO.get("UNIQUE_FLOW_OBJECT_ID"), (String)fO.get("FLOW_OBJECT_NAME"));
               ((FlowTimer)flowObject).setTimerUnit(unit);
               ((FlowTimer)flowObject).setTimerValue(timerValue);
            } else {
               String cl = getFlowObjectClass((Integer)fO.get("FLOW_OBJECT_TYPE"));
               Class objectClass = Class.forName(cl);
               Constructor constructor = objectClass.getConstructor(Long.class, String.class);
               flowObject = (FlowObject)constructor.newInstance(fO.get("UNIQUE_FLOW_OBJECT_ID"), fO.get("FLOW_OBJECT_NAME"));
               flowObject.build(fData);
            }

            flowObject.setOrder(((Long)fO.get("FLOW_OBJECT_ID")).intValue());
            flowObject.setType((Integer)fO.get("FLOW_OBJECT_TYPE"));
            flow.addFlowObjectInMap(flowObject);
         }

         Iterator<Row> connections = dObj.getRows("ADSFlowObjectConnections");

         while (connections.hasNext()) {
            Row connection = connections.next();
            Long sourceId = (Long)connection.get("SOURCE_UNIQUE_FLOW_OBJECT_ID");
            String sourceNode = (String)connection.get("SOURCE_NODE");
            FlowObject target = flow.getFlowObject((Long)connection.get("TARGET_UNIQUE_FLOW_OBJECT_ID"));
            flow.getFlowObject(sourceId).bindNode(target, sourceNode);
         }
      }

      return flow;
   }

   public static DataObject createFlow(JSONObject flowDetails, DataObject dO) throws JSONException, DataAccessException {
      if (dO == null) {
         dO = new WritableDataObject();
      }

      Row r = new Row("ADSFlowDetails");
      r.set("FLOW_NAME", flowDetails.optString("FLOW_NAME", null));
      r.set("DESCRIPTION", flowDetails.optString("DESCRIPTION"));
      r.set("FLOW_TYPE", flowDetails.optInt("FLOW_TYPE"));
      r.set("CREATED_BY", flowDetails.getLong("CREATED_BY"));
      r.set("MODIFIED_BY", flowDetails.getLong("CREATED_BY"));
      Timestamp t = new Timestamp(System.currentTimeMillis());
      r.set("CREATED_ON", t);
      r.set("MODIFIED_ON", t);
      r.set("EXTENDED_PROPERTIES", flowDetails.opt("EXTENDED_PROPERTIES"));
      dO.addRow(r);
      UniqueValueHolder flowId = (UniqueValueHolder)r.get("FLOW_ID");
      JSONObject flow = flowDetails.getJSONObject("FLOW");
      JSONArray flowObjects = flow.getJSONArray("FLOW_OBJECTS");
      HashMap flowObjectIds = new HashMap();

      for (int i = 0; i < flowObjects.length(); i++) {
         JSONObject flowObject = flowObjects.getJSONObject(i);
         Row fo = new Row("ADSFlowObjects");
         fo.set("FLOW_OBJECT_ID", i);
         fo.set("FLOW_ID", flowId);
         fo.set("FLOW_OBJECT_TYPE", flowObject.getInt("FLOW_OBJECT_TYPE"));
         fo.set("FLOW_OBJECT_NAME", flowObject.get("FLOW_OBJECT_NAME"));
         fo.set("DESCRIPTION", flowObject.optString("DESCRIPTION"));
         fo.set("FLOW_OBJECT_CUSTOM_CLASS", flowObject.opt("FLOW_OBJECT_CUSTOM_CLASS"));
         fo.set("POSITION_X", flowObject.get("POSITION_X"));
         fo.set("POSITION_Y", flowObject.get("POSITION_Y"));
         fo.set("EXTENDED_PROPERTIES", flowObject.opt("EXTENDED_PROPERTIES"));
         dO.addRow(fo);
         flowObjectIds.put(i, fo.get("UNIQUE_FLOW_OBJECT_ID"));
         if (flowObject.has("OBJECT_DATA")) {
            JSONObject fObjData = flowObject.getJSONObject("OBJECT_DATA");
            Iterator<String> it = fObjData.keys();

            while (it.hasNext()) {
               String key = it.next();
               Row dRow = new Row("ADSFlowObjectData");
               dRow.set("PROPERTY_NAME", key);
               dRow.set("PROPERTY_VALUE", fObjData.get(key));
               dRow.set("UNIQUE_FLOW_OBJECT_ID", fo.get("UNIQUE_FLOW_OBJECT_ID"));
               dO.addRow(dRow);
            }
         }
      }

      JSONArray connections = flow.getJSONArray("CONNECTIONS");

      for (int ix = 0; ix < connections.length(); ix++) {
         JSONObject connection = connections.getJSONObject(ix);
         Row con = new Row("ADSFlowObjectConnections");
         con.set("FLOW_ID", flowId);
         con.set("FLOW_CONNECTION_ID", ix);
         con.set("SOURCE_UNIQUE_FLOW_OBJECT_ID", flowObjectIds.get(connection.getInt("SOURCE_ID")));
         con.set("TARGET_UNIQUE_FLOW_OBJECT_ID", flowObjectIds.get(connection.getInt("TARGET_ID")));
         con.set("SOURCE_NODE", connection.get("SOURCE_NODE"));
         con.set("TARGET_NODE", connection.get("TARGET_NODE"));
         dO.addRow(con);
         connection.put("CONNECTION_ROW", con);
      }

      return dO;
   }

   public static JSONObject getFlowDetails(Long flowId, DataObject dObj, ADSResourceBundle rb) throws DataAccessException, JSONException {
      JSONObject flow = new JSONObject();
      if (dObj == null) {
         dObj = getFlowDataObject(flowId);
      }

      Row r = dObj.getFirstRow("ADSFlowDetails");
      flow.put("FLOW_ID", flowId);
      flow.put("FLOW_NAME", rb.getString((String)r.get("FLOW_NAME")));
      flow.put("DESCRIPTION", rb.getString((String)r.get("DESCRIPTION")));
      flow.put("FLOW_TYPE", r.get("FLOW_TYPE"));
      flow.put("CREATED_BY", r.get("CREATED_BY"));
      flow.put("MODIFIED_BY", r.get("CREATED_BY"));
      flow.put("CREATED_ON", r.get("CREATED_ON"));
      flow.put("MODIFIED_ON", r.get("MODIFIED_ON"));
      flow.put("EXTENDED_PROPERTIES", r.get("EXTENDED_PROPERTIES"));
      dObj.sortRows("ADSFlowObjects", new SortColumn[]{new SortColumn(Column.getColumn("ADSFlowObjects", "FLOW_OBJECT_ID"), true)});
      Iterator<Row> rowIterator = dObj.getRows("ADSFlowObjects");
      JSONArray flowObjects = new JSONArray();
      int index = 0;
      HashMap flowObjectIds = new HashMap();

      while (rowIterator.hasNext()) {
         Row f = rowIterator.next();
         JSONObject flowObject = new JSONObject();
         flowObject.put("FLOW_OBJECT_ID", f.get("FLOW_OBJECT_ID"));
         flowObject.put("UNIQUE_FLOW_OBJECT_ID", f.get("UNIQUE_FLOW_OBJECT_ID"));
         flowObject.put("FLOW_ID", flowId);
         flowObject.put("FLOW_OBJECT_TYPE", f.get("FLOW_OBJECT_TYPE"));
         flowObject.put("FLOW_OBJECT_NAME", rb.getString((String)f.get("FLOW_OBJECT_NAME")));
         HashMap type = getFlowObjectTypeMap().get(f.get("FLOW_OBJECT_TYPE"));
         flowObject.put("FLOW_OBJECT_TYPE_NAME", type.get("FLOW_OBJECT_TYPE_NAME"));
         flowObject.put("FLOW_OBJECT_COMPONENT", type.get("FLOW_OBJECT_COMPONENT"));
         flowObject.put("SOURCE_NODES", type.get("SOURCE_NODES"));
         flowObject.put("TARGET_NODES", type.get("TARGET_NODES"));
         flowObject.put("FLOW_OBJECT_STYLE_CLASS", type.get("FLOW_OBJECT_STYLE_CLASS"));
         flowObject.put("DESCRIPTION", rb.getString((String)f.get("DESCRIPTION")));
         flowObject.put("FLOW_OBJECT_CUSTOM_CLASS", f.get("FLOW_OBJECT_CUSTOM_CLASS"));
         flowObject.put("POSITION_X", f.get("POSITION_X"));
         flowObject.put("POSITION_Y", f.get("POSITION_Y"));
         flowObject.put("EXTENDED_PROPERTIES", f.get("EXTENDED_PROPERTIES"));
         flowObjectIds.put(flowObject.get("UNIQUE_FLOW_OBJECT_ID"), index);
         index++;
         Iterator<Row> objectData = dObj.getRows(
            "ADSFlowObjectData", new Criteria(Column.getColumn("ADSFlowObjectData", "UNIQUE_FLOW_OBJECT_ID"), f.get("UNIQUE_FLOW_OBJECT_ID"), 0)
         );
         JSONObject data = new JSONObject();

         while (objectData.hasNext()) {
            Row d = objectData.next();
            data.put((String)d.get("PROPERTY_NAME"), d.get("PROPERTY_VALUE"));
         }

         JSONObject d = new JSONObject();
         d.put("OBJECT_DATA", data);
         d.put("FLOW_OBJECT_TYPE", f.get("FLOW_OBJECT_TYPE"));
         flowObject.put("DATA", d);
         flowObjects.put(flowObject);
      }

      flow.put("FLOW_OBJECTS", flowObjects);
      Iterator<Row> cRows = dObj.getRows("ADSFlowObjectConnections");
      JSONArray connections = new JSONArray();
      int var15 = 0;

      while (cRows.hasNext()) {
         Row cRow = cRows.next();
         JSONObject connection = new JSONObject();
         connection.put("FLOW_ID", flowId);
         connection.put("FLOW_CONNECTION_ID", var15);
         connection.put("SOURCE_ID", flowObjectIds.get(cRow.get("SOURCE_UNIQUE_FLOW_OBJECT_ID")));
         connection.put("TARGET_ID", flowObjectIds.get(cRow.get("TARGET_UNIQUE_FLOW_OBJECT_ID")));
         connection.put("SOURCE_NODE", cRow.get("SOURCE_NODE"));
         connection.put("TARGET_NODE", cRow.get("TARGET_NODE"));
         connections.put(connection);
      }

      flow.put("CONNECTIONS", connections);
      return flow;
   }

   public static DataObject getFlowDataObject(Long flowId) throws DataAccessException {
      List<String> tables = new ArrayList<>();
      tables.add("ADSFlowDetails");
      tables.add("ADSFlowObjects");
      tables.add("ADSFlowObjectConnections");
      tables.add("ADSFlowObjectTypes");
      tables.add("ADSFlowObjectData");
      List<String> optionals = new ArrayList<>();
      optionals.add("ADSFlowObjectConnections");
      optionals.add("ADSFlowObjectData");
      Criteria c = new Criteria(Column.getColumn("ADSFlowDetails", "FLOW_ID"), flowId, 0);
      return CommonUtil.getPersistenceLite().get(tables, optionals, c);
   }

   public static void createTimer(Long executionId, Flow flow, FlowTimer timer) throws Exception {
      WritableDataObject dObj = new WritableDataObject();
      Row scheduleRow = new Row("Schedule");
      scheduleRow.set("SCHEDULE_NAME", "Flow_Timer_" + timer.getId());
      scheduleRow.set("DESCRIPTION", "Flow timer for execution id:" + executionId + " of flow id:" + flow.getFlowId());
      dObj.addRow(scheduleRow);
      CalendarRowConfig calRowConf = new CalendarRowConfig();
      Long timerWaitInMillis = System.currentTimeMillis() + timer.getWaitInMillis();
      Calendar c = Calendar.getInstance();
      c.setTimeInMillis(timerWaitInMillis);
      calRowConf.setStartDate(c.get(5), c.get(2), c.get(1));
      calRowConf.setExecutionTime(c.get(10), c.get(12), c.get(13));
      calRowConf.setScheduleType(ScheduleType.NONE);
      Row calendar = calRowConf.toCalendarRow();
      calendar.set("SCHEDULE_ID", scheduleRow.get("SCHEDULE_ID"));
      dObj.addRow(calendar);
      Long taskId = SchedulerUtil.getTaskId("FlowTimerTask");
      Row taskInputRow = new Row("Task_Input");
      taskInputRow.set("SCHEDULE_ID", scheduleRow.get("SCHEDULE_ID"));
      taskInputRow.set("TASK_ID", taskId);
      dObj.addRow(taskInputRow);
      Row taskRow = new Row("Scheduled_Task");
      taskRow.set("SCHEDULE_ID", scheduleRow.get("SCHEDULE_ID"));
      taskRow.set("AUDIT_FLAG", true);
      taskRow.set("TASK_ID", taskId);
      taskRow.set("TRANSACTION_TIME", -1);
      taskRow.set("SKIP_MISSED_SCHEDULE", true);
      dObj.addRow(taskRow);
      Row r = new Row("ADSFlowTimers");
      r.set("FLOW_EXECUTION_ID", executionId);
      r.set("UNIQUE_FLOW_OBJECT_ID", timer.getId());
      r.set("TIMER_TYPE", 1);
      r.set("SCHEDULE_ID", scheduleRow.get("SCHEDULE_ID"));
      r.set("WAIT_TIME_MILLIS", timer.getWaitInMillis());
      dObj.addRow(r);
      CommonUtil.getPersistenceLite().add(dObj);
   }

   public static Long getExecutionId(Flow flow) throws DataAccessException {
      Row r = new Row("ADSFlowExecutionDetails");
      r.set("FLOW_ID", flow.getFlowId());
      r.set("START_TIME", new Timestamp(System.currentTimeMillis()));
      WritableDataObject dO = new WritableDataObject();
      dO.addRow(r);
      CommonUtil.getPersistenceLite().add(dO);
      return (Long)r.get("FLOW_EXECUTION_ID");
   }

   public static DataObject updateFlow(JSONObject flowDetails, DataObject dO) throws JSONException, DataAccessException {
      List<String> tables = new ArrayList<>();
      tables.add("ADSFlowDetails");
      tables.add("ADSFlowObjects");
      tables.add("ADSFlowObjectConnections");
      tables.add("ADSFlowObjectData");
      Row r = new Row("ADSFlowDetails");
      r.set("FLOW_NAME", flowDetails.optString("FLOW_NAME", null));
      r.set("DESCRIPTION", flowDetails.optString("DESCRIPTION"));
      r.set("FLOW_TYPE", flowDetails.optInt("FLOW_TYPE"));
      r.set("MODIFIED_BY", flowDetails.getLong("MODIFIED_BY"));
      Timestamp t = new Timestamp(System.currentTimeMillis());
      r.set("CREATED_ON", t);
      r.set("MODIFIED_ON", t);
      r.set("EXTENDED_PROPERTIES", flowDetails.opt("EXTENDED_PROPERTIES"));
      dO.addRow(r);
      UniqueValueHolder flowId = (UniqueValueHolder)r.get("FLOW_ID");
      JSONObject flow = flowDetails.getJSONObject("FLOW");
      JSONArray flowObjects = flow.getJSONArray("FLOW_OBJECTS");
      HashMap flowObjectIds = new HashMap();

      for (int i = 0; i < flowObjects.length(); i++) {
         JSONObject flowObject = flowObjects.getJSONObject(i);
         Row fo = new Row("ADSFlowObjects");
         fo.set("FLOW_OBJECT_ID", i);
         fo.set("FLOW_ID", flowId);
         fo.set("FLOW_OBJECT_TYPE", flowObject.getInt("FLOW_OBJECT_TYPE"));
         fo.set("FLOW_OBJECT_NAME", flowObject.get("FLOW_OBJECT_NAME"));
         fo.set("DESCRIPTION", flowObject.optString("DESCRIPTION"));
         fo.set("FLOW_OBJECT_CUSTOM_CLASS", flowObject.opt("FLOW_OBJECT_CUSTOM_CLASS"));
         fo.set("POSITION_X", flowObject.get("POSITION_X"));
         fo.set("POSITION_Y", flowObject.get("POSITION_Y"));
         fo.set("EXTENDED_PROPERTIES", flowObject.opt("EXTENDED_PROPERTIES"));
         dO.addRow(fo);
         flowObjectIds.put(i, fo.get("UNIQUE_FLOW_OBJECT_ID"));
         if (flowObject.has("OBJECT_DATA")) {
            JSONObject fObjData = flowObject.getJSONObject("OBJECT_DATA");
            Iterator<String> it = fObjData.keys();

            while (it.hasNext()) {
               String key = it.next();
               Row dRow = new Row("ADSFlowObjectData");
               dRow.set("PROPERTY_NAME", key);
               dRow.set("PROPERTY_VALUE", fObjData.get(key));
               dRow.set("UNIQUE_FLOW_OBJECT_ID", fo.get("UNIQUE_FLOW_OBJECT_ID"));
               dO.addRow(dRow);
            }
         }
      }

      JSONArray connections = flow.getJSONArray("CONNECTIONS");

      for (int ix = 0; ix < connections.length(); ix++) {
         JSONObject connection = connections.getJSONObject(ix);
         Row con = new Row("ADSFlowObjectConnections");
         con.set("FLOW_ID", flowId);
         con.set("FLOW_CONNECTION_ID", ix);
         con.set("SOURCE_UNIQUE_FLOW_OBJECT_ID", flowObjectIds.get(connection.getInt("SOURCE_ID")));
         con.set("TARGET_UNIQUE_FLOW_OBJECT_ID", flowObjectIds.get(connection.getInt("TARGET_ID")));
         con.set("SOURCE_NODE", connection.get("SOURCE_NODE"));
         con.set("TARGET_NODE", connection.get("TARGET_NODE"));
         dO.addRow(con);
         connection.put("CONNECTION_ROW", con);
      }

      return dO;
   }

   public static void deleteFlow(Long id) throws DataAccessException {
      List<String> tables = new ArrayList<>();
      tables.add("ADSFlowTimers");
      tables.add("ADSFlowObjects");
      tables.add("Schedule");
      tables.add("ADSFlowDetails");
      List<String> opts = new ArrayList<>();
      opts.add("ADSFlowTimers");
      DataObject dObj = CommonUtil.getPersistenceLite().get(tables, new Criteria(Column.getColumn("ADSFlowObjects", "FLOW_ID"), id, 0));
      if (!dObj.isEmpty()) {
         Iterator<Row> rows = dObj.getRows("Schedule");

         while (rows.hasNext()) {
            dObj.deleteRow(rows.next());
         }

         Row f = dObj.getFirstRow("ADSFlowDetails");
         dObj.deleteRow(f);
      }

      CommonUtil.getPersistenceLite().update(dObj);
   }
}

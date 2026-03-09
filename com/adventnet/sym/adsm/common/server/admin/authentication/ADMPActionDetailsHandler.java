package com.adventnet.sym.adsm.common.server.admin.authentication;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;

public class ADMPActionDetailsHandler {
   public static ArrayList getActionDetails(Long id) {
      ArrayList ret = new ArrayList();

      try {
         SelectQuery query = new SelectQueryImpl(new Table("ADMPActionDetails"));
         Column col = new Column("ADMPActionDetails", "action_id");
         SortColumn sort = new SortColumn(col, true);
         Column col1 = new Column("ADMPActionDetails", "PRIORITY");
         SortColumn sort1 = new SortColumn(col1, true);
         ArrayList list = new ArrayList();
         list.add(sort);
         list.add(sort1);
         query.addSortColumns(list);
         Criteria crit = new Criteria(new Column("ADMPActionDetails", "PARENT_ID"), id, 0);
         query.setCriteria(crit);
         DataObject obj = CommonUtil.getPersistence().get(query);
         Iterator it = obj.getRows("ADMPActionDetails");

         while (it.hasNext()) {
            Hashtable hash = new Hashtable();
            Row r = (Row)it.next();
            Long id1 = (Long)r.get("ACTION_ID");
            hash.put("ACTION_NAME", r.get("ACTION_NAME"));
            hash.put("ACTION_ID", id1);
            ret.add(hash);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      System.out.println(" TTTTTTTT 111 " + ret);
      return ret;
   }

   public static DataObject getActionDetailsObj(String action) {
      DataObject obj = null;

      try {
         SelectQuery query = new SelectQueryImpl(new Table("ADMPActionDetails"));
         Column col = new Column("ADMPActionDetails", action);
         SortColumn sort = new SortColumn(col, true);
         Column col1 = new Column("ADMPActionDetails", "PRIORITY");
         SortColumn sort1 = new SortColumn(col1, true);
         ArrayList list = new ArrayList();
         list.add(sort);
         list.add(sort1);
         query.addSortColumns(list);
         query.addSelectColumn(new Column("ADMPActionDetails", "*"));
         obj = CommonUtil.getPersistence().get(query);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return obj;
   }

   public static ArrayList getActionDetails() {
      ArrayList ret = new ArrayList();

      try {
         SelectQuery query = new SelectQueryImpl(new Table("ADMPActionDetails"));
         Column col = new Column("ADMPActionDetails", "action_id");
         SortColumn sort = new SortColumn(col, true);
         Column col1 = new Column("ADMPActionDetails", "PRIORITY");
         SortColumn sort1 = new SortColumn(col1, true);
         ArrayList list = new ArrayList();
         list.add(sort);
         list.add(sort1);
         query.addSortColumns(list);
         DataObject obj = CommonUtil.getPersistence().get(query);
         Criteria crit = new Criteria(new Column("ADMPActionDetails", "PARENT_ID"), null, 0);
         ret = getActionDetails(obj, crit);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      System.out.println(" TTTTTTTT 222 " + ret);
      return ret;
   }

   public static ArrayList getActionDetails(DataObject obj, Criteria crit) {
      ArrayList l = new ArrayList();

      try {
         Iterator it = obj.getRows("ADMPActionDetails", crit);

         while (it.hasNext()) {
            Hashtable hash = new Hashtable();
            Row r = (Row)it.next();
            Long id = (Long)r.get("ACTION_ID");
            hash.put("ACTION_NAME", r.get("ACTION_NAME"));
            hash.put("ACTION_ID", id);
            Criteria c = new Criteria(new Column("ADMPActionDetails", "PARENT_ID"), id, 0);
            ArrayList child = getActionDetails(obj, c);
            if (child.size() > 0) {
               hash.put("CHILD_LIST", child);
            }

            l.add(hash);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      System.out.println(" TTTTTTTT " + l);
      return l;
   }
}

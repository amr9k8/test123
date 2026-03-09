package com.adventnet.sym.adsm.common.server;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.util.Hashtable;
import java.util.Iterator;

public class UrlClicksHandler {
   private static UrlClicksHandler handler = null;
   private DataObject dataObj = null;
   private int noOfClicks = 0;

   private UrlClicksHandler() {
      this.getURLs();
   }

   public static UrlClicksHandler getInstance() {
      if (handler == null) {
         synchronized (UrlClicksHandler.class) {
            if (handler == null) {
               handler = new UrlClicksHandler();
            }
         }
      }

      return handler;
   }

   public void updateClicks(String url) {
      url = url.substring(1);

      try {
         Iterator rows = this.dataObj.getRows("ADSMUrlClicks");
         int minRemainCount = -1;
         Row matchRow = null;

         while (rows.hasNext()) {
            Row r = (Row)rows.next();
            String s = (String)r.get("URL_STRING");
            if (url.startsWith(s)) {
               int remainCount = url.compareTo(s);
               if (minRemainCount == -1 || remainCount <= minRemainCount) {
                  minRemainCount = remainCount;
                  matchRow = r;
               }
            }
         }

         if (matchRow != null) {
            Long val = (Long)matchRow.get("NO_OF_CLICKS");
            matchRow.set("NO_OF_CLICKS", new Long(val + 1L));
            this.dataObj.updateRow(matchRow);
            this.noOfClicks++;
         }

         if (this.noOfClicks == 10) {
            this.update();
            this.noOfClicks = 0;
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public void reset() {
      try {
         Iterator rows = this.dataObj.getRows("ADSMUrlClicks");

         while (rows.hasNext()) {
            Row r = (Row)rows.next();
            r.set("NO_OF_CLICKS", new Long(0L));
            this.dataObj.updateRow(r);
         }

         this.update();
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public void update() {
      try {
         CommonUtil.getPersistence().update(this.dataObj);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public String getString() {
      StringBuffer buf = new StringBuffer();

      try {
         Iterator rows = this.dataObj.getRows("ADSMUrlClicks");
         Hashtable hash = new Hashtable();

         while (rows.hasNext()) {
            Row r = (Row)rows.next();
            Integer featureId = (Integer)r.get("FEATURE_ID");
            Long val = (Long)r.get("NO_OF_CLICKS");
            if (hash.get(featureId) != null) {
               val = val + (Long)hash.get(featureId);
            }

            hash.put(featureId, val);
         }

         rows = this.dataObj.getRows("ADSMUrlClicks");

         while (rows.hasNext()) {
            Row r = (Row)rows.next();
            Integer featureId = (Integer)r.get("FEATURE_ID");
            if (hash.get(featureId) != null) {
               Long val = (Long)hash.remove(featureId);
               String s = Long.toHexString(val);
               if (s.length() > 3) {
                  s = s.substring(0, 3);
               } else if (s.length() == 2) {
                  s = "0" + s;
               } else if (s.length() == 1) {
                  s = "00" + s;
               }

               buf.append(s);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      this.reset();
      return buf.toString();
   }

   private void getURLs() {
      try {
         SelectQuery query = new SelectQueryImpl(new Table("ADSMUrlClicks"));
         Criteria criter = new Criteria(new Column("ADSMUrlClicks", "URL_STRING"), "", 1);
         query.setCriteria(criter);
         query.addSortColumn(new SortColumn("ADSMUrlClicks", "FEATURE_ID", true));
         query.addSelectColumn(new Column("ADSMUrlClicks", "URL_ID"));
         query.addSelectColumn(new Column("ADSMUrlClicks", "FEATURE_ID"));
         query.addSelectColumn(new Column("ADSMUrlClicks", "URL_STRING"));
         query.addSelectColumn(new Column("ADSMUrlClicks", "NO_OF_CLICKS"));
         this.dataObj = CommonUtil.getPersistence().get(query);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }
}

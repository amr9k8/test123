package com.adventnet.customview;

import com.adventnet.customview.service.ServiceConfiguration;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Hashtable;

public class CustomViewRequest implements Serializable, Cloneable {
   private HashMap<String, Object> userProps = new HashMap<>();
   String customViewConfigurationName;
   protected Hashtable serviceConfigurations = null;
   SelectQuery selectQuery;
   DataObject customViewConfiguration;
   RequestContext requestContext;
   private boolean isNew;

   public CustomViewRequest(SelectQuery selectQuery) {
      this.selectQuery = selectQuery;
   }

   public CustomViewRequest(DataObject customViewConfiguration) {
      this.customViewConfiguration = customViewConfiguration;
   }

   public CustomViewRequest(String customViewConfigurationName) {
      this.setCustomViewConfigurationName(customViewConfigurationName);
   }

   public String getCustomViewConfigurationName() {
      return this.customViewConfigurationName;
   }

   /** @deprecated */
   public void setCustomViewConfigurationName(String v) {
      this.customViewConfigurationName = v;
   }

   public synchronized ServiceConfiguration putServiceConfiguration(ServiceConfiguration serviceConfiguration) {
      if (this.serviceConfigurations == null) {
         this.serviceConfigurations = new Hashtable();
      }

      return this.serviceConfigurations.put(serviceConfiguration.getServiceName(), serviceConfiguration);
   }

   public synchronized ServiceConfiguration getServiceConfiguration(String serviceName) {
      return this.serviceConfigurations == null ? null : (ServiceConfiguration)this.serviceConfigurations.get(serviceName);
   }

   public SelectQuery getSelectQuery() throws CustomViewException {
      if (this.selectQuery != null) {
         return this.selectQuery;
      } else {
         try {
            if (this.selectQuery == null && this.customViewConfiguration != null) {
               SelectQuery[] queriesInDO = QueryUtil.getSelectQueryFromDO(this.customViewConfiguration);
               this.selectQuery = queriesInDO[0];
            } else if (this.customViewConfigurationName != null) {
               DataObject queryDO = DataAccess.get(
                  "SelectQuery", new Criteria(Column.getColumn("CustomViewConfiguration", "CVNAME"), this.customViewConfigurationName, 0)
               );
               Row selectQueryRow = queryDO.getRow("SelectQuery");
               if (selectQueryRow == null) {
                  throw new CustomViewException("No CustomViewConfiguration with this name :: [" + this.customViewConfigurationName + "] found");
               }

               this.selectQuery = QueryUtil.getSelectQuery((Long)selectQueryRow.get(1));
            }
         } catch (DataAccessException var3) {
            throw new CustomViewException(var3);
         }

         return this.selectQuery;
      }
   }

   public void setSelectQuery(SelectQuery v) {
      this.selectQuery = v;
   }

   public synchronized ServiceConfiguration removeServiceConfiguration(String serviceName) {
      return this.serviceConfigurations == null ? null : (ServiceConfiguration)this.serviceConfigurations.remove(serviceName);
   }

   public DataObject getCustomViewConfiguration() {
      return this.customViewConfiguration;
   }

   public void setCustomViewConfiguration(DataObject v) {
      this.customViewConfiguration = v;
   }

   public RequestContext getRequestContext() {
      return this.requestContext;
   }

   public void setRequestContext(RequestContext v) {
      this.requestContext = v;
   }

   public void setNew(boolean isNew) {
      this.isNew = isNew;
   }

   public boolean isNew() {
      return this.isNew;
   }

   @Override
   public Object clone() {
      try {
         CustomViewRequest cvRequest = (CustomViewRequest)super.clone();
         cvRequest.customViewConfigurationName = this.customViewConfigurationName;
         cvRequest.isNew = this.isNew;
         if (this.customViewConfiguration != null) {
         }

         if (this.selectQuery != null) {
            cvRequest.selectQuery = (SelectQuery)this.selectQuery.clone();
         }

         if (this.serviceConfigurations != null) {
            cvRequest.serviceConfigurations = (Hashtable)this.serviceConfigurations.clone();
         }

         if (this.requestContext != null) {
            cvRequest.setRequestContext((RequestContext)this.requestContext.clone());
         }

         return cvRequest;
      } catch (CloneNotSupportedException var3) {
         InternalError internalError = new InternalError("Could not clone CustomViewRequest");
         internalError.initCause(var3);
         throw internalError;
      }
   }

   @Override
   public String toString() {
      StringBuffer buff = new StringBuffer();
      buff.append("<CustomViewRequest>");
      buff.append("\n\t<CustomViewConfiguration>");
      buff.append(this.customViewConfiguration);
      buff.append("\n\t</CustomViewConfiguration>");
      buff.append("\n\t<CustomViewConfiguration-CheckoutInfo>");
      buff.append("\n\t<CustomViewConfigurationName>" + this.customViewConfigurationName + "</CustomViewConfigurationName>");
      buff.append("\n\t<SelectQuery>");
      buff.append(this.selectQuery);
      buff.append("\n\t</SelectQuery>");
      buff.append("\n\t</CustomViewConfiguration-CheckoutInfo>");
      buff.append("\n\t<ServiceConfigurations>");
      buff.append(this.serviceConfigurations);
      buff.append("\n\t</ServiceConfigurations>");
      buff.append("</CustomViewRequest>");
      return buff.toString();
   }

   public void set(String key, Object value) {
      this.userProps.put(key, value);
   }

   public Object get(String key) {
      return this.userProps.get(key);
   }

   public Object getWithDefault(String key, Object defaultValue) {
      return this.userProps.containsKey(key) ? this.userProps.get(key) : defaultValue;
   }
}

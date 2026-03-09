package org.apache.catalina.valves;

import com.adventnet.iam.security.SecurityLogRequestWrapper;
import java.io.CharArrayWriter;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeSet;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import javax.servlet.ServletRequest;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.AbstractAccessLogValve.AccessLogElement;
import org.apache.catalina.valves.AbstractAccessLogValve.DateAndTimeElement;
import org.apache.catalina.valves.AbstractAccessLogValve.ThreadNameElement;
import org.apache.catalina.valves.ExtendedAccessLogValve.CookieElement;
import org.apache.catalina.valves.ExtendedAccessLogValve.PatternTokenizer;
import org.apache.catalina.valves.ExtendedAccessLogValve.RequestAttributeElement;
import org.apache.catalina.valves.ExtendedAccessLogValve.ResponseAllHeaderElement;
import org.apache.catalina.valves.ExtendedAccessLogValve.ServletContextElement;
import org.apache.catalina.valves.ExtendedAccessLogValve.SessionAttributeElement;
import org.apache.juli.logging.Log;
import org.apache.juli.logging.LogFactory;

public class MEAccessLogValve extends ExtendedAccessLogValve {
   private static final Log LOG = LogFactory.getLog(MEAccessLogValve.class);
   private static final Logger LOGGER = Logger.getLogger(MEAccessLogValve.class.getName());
   protected static final List<String> EXCLUDE_PARAMS = Arrays.asList("j_username", "j_password");
   protected static final Set<String> EXCLUDE_HEADERS = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
   protected boolean defaultLogger = true;
   protected String dateFormat = "yyyy-MM-dd";

   protected synchronized void open() {
      if (this.defaultLogger) {
         super.open();
      }
   }

   public boolean isDefaultLogger() {
      return this.defaultLogger;
   }

   public void setDefaultLogger(boolean defaultLogger) {
      this.defaultLogger = defaultLogger;
   }

   public MEAccessLogValve() {
      Handler[] ha = LOGGER.getHandlers();
      if (!Objects.isNull(ha) && ha.length > 0) {
         this.setDefaultLogger(false);
      }

      for (int i = 0; i < ha.length; i++) {
         ha[i].setFormatter(new MEAccessLogValve.NoFormat());
      }
   }

   public void log(CharArrayWriter message) {
      if (!this.isDefaultLogger()) {
         LOGGER.info(message.append('\n').toString());
      } else {
         super.log(message);
      }
   }

   protected AccessLogElement getXParameterElement(PatternTokenizer tokenizer) throws IOException {
      if (!tokenizer.hasSubToken()) {
         this.logData(sm.getString("extendedAccessLogValve.badXParam"));
         return null;
      } else {
         String token = tokenizer.getToken();
         if ("threadname".equals(token)) {
            return new ThreadNameElement();
         } else if (!tokenizer.hasParameter()) {
            this.logData(sm.getString("extendedAccessLogValve.badXParam"));
            return null;
         } else {
            String parameter = tokenizer.getParameter();
            if (parameter == null) {
               this.logData(sm.getString("extendedAccessLogValve.noClosing"));
               return null;
            } else if ("A".equals(token)) {
               return new ServletContextElement(parameter);
            } else if ("C".equals(token)) {
               return new CookieElement(parameter);
            } else if ("R".equals(token)) {
               return new RequestAttributeElement(parameter);
            } else if ("S".equals(token)) {
               return new SessionAttributeElement(parameter);
            } else if ("H".equals(token)) {
               return this.getServletRequestElement(parameter);
            } else if ("P".equals(token)) {
               return new MEAccessLogValve.RequestParameterElement(parameter);
            } else if ("O".equals(token)) {
               return new ResponseAllHeaderElement(parameter);
            } else {
               this.logData(sm.getString("extendedAccessLogValve.badXParamValue", new Object[]{token}));
               return null;
            }
         }
      }
   }

   protected AccessLogElement getClientToServerElement(PatternTokenizer tokenizer) throws IOException {
      if (tokenizer.hasSubToken()) {
         return super.getClientToServerElement(tokenizer);
      } else if (tokenizer.hasParameter()) {
         String parameter = tokenizer.getParameter();
         if (parameter == null) {
            this.logData(sm.getString("extendedAccessLogValve.noClosing"));
            return null;
         } else {
            return new MEAccessLogValve.RequestHeaderElement(parameter);
         }
      } else {
         this.logData(sm.getString("extendedAccessLogValve.decodeError", new Object[]{tokenizer.getRemains()}));
         return null;
      }
   }

   public void logData(String message) {
      if (!this.isDefaultLogger()) {
         LOGGER.log(Level.SEVERE, message);
      } else {
         LOG.error(message);
      }
   }

   protected AccessLogElement getLogElement(String token, PatternTokenizer tokenizer) throws IOException {
      if ("streamcontent".equals(token)) {
         return new MEAccessLogValve.StreamElement();
      } else if ("date".equals(token)) {
         if (tokenizer.hasSubToken() && tokenizer.getToken().equalsIgnoreCase("format")) {
            this.dateFormat = tokenizer.getParameter();
         }

         return new DateAndTimeElement(this, this.dateFormat);
      } else {
         return (AccessLogElement)("time".equals(token) && !tokenizer.hasSubToken()
            ? new DateAndTimeElement(this, "HH:mm:ss")
            : super.getLogElement(token, tokenizer));
      }
   }

   static {
      EXCLUDE_HEADERS.add("cookie");
   }

   public static class NoFormat extends Formatter {
      @Override
      public synchronized String format(LogRecord record) {
         return record.getMessage();
      }
   }

   protected static class RequestHeaderElement implements AccessLogElement {
      private final String header;

      public RequestHeaderElement(String header) {
         this.header = header;
      }

      public void addElement(CharArrayWriter buf, Date date, Request request, Response response, long time) {
         if (request.getAttribute("com.adventnet.iam.security.SecurityLogRequestWrapper") != null) {
            StringJoiner headers = new StringJoiner(", ", "{", "}");
            headers.setEmptyValue("-");
            SecurityLogRequestWrapper requestWrapper = (SecurityLogRequestWrapper)request.getAttribute("com.adventnet.iam.security.SecurityLogRequestWrapper");
            if (this.header.equals("all")) {
               Enumeration<String> headerNames = requestWrapper.getHeaderNames();

               while (headerNames.hasMoreElements()) {
                  String headerName = headerNames.nextElement();
                  headers.add(headerName + " : " + ExtendedAccessLogValve.wrap(requestWrapper.getHeader(headerName)));
               }

               buf.append(headers.toString());
               return;
            }

            buf.append(ExtendedAccessLogValve.wrap(requestWrapper.getHeader(this.header)));
         } else {
            if (request.getUserPrincipal() != null) {
               buf.append(ExtendedAccessLogValve.wrap("-"));
               return;
            }

            StringJoiner headers = new StringJoiner(", ", "{", "}");
            headers.setEmptyValue("-");
            if (this.header.equals("all")) {
               Enumeration<String> headerNames = request.getHeaderNames();

               while (headerNames.hasMoreElements()) {
                  String headerName = headerNames.nextElement();
                  if (MEAccessLogValve.EXCLUDE_HEADERS.contains(headerName)) {
                     headers.add(headerName + " : *****");
                  } else {
                     headers.add(headerName + " : " + ExtendedAccessLogValve.wrap(request.getHeader(headerName)));
                  }
               }

               buf.append(headers.toString());
               return;
            }

            buf.append(ExtendedAccessLogValve.wrap(request.getHeader(this.header)));
         }
      }
   }

   protected static class RequestParameterElement implements AccessLogElement {
      private final String parameter;

      public RequestParameterElement(String parameter) {
         this.parameter = parameter;
      }

      private String urlEncode(String value) {
         if (null != value && value.length() != 0) {
            try {
               return URLEncoder.encode(value, "UTF-8");
            } catch (UnsupportedEncodingException var3) {
               return null;
            }
         } else {
            return null;
         }
      }

      private void logRequestParam(CharArrayWriter buf, ServletRequest request) {
         if (!this.parameter.equals("all")) {
            buf.append(ExtendedAccessLogValve.wrap(this.urlEncode(request.getParameter(this.parameter))));
         } else if (!(request instanceof SecurityLogRequestWrapper) && ((Request)request).getRemoteUser() != null) {
            buf.append(ExtendedAccessLogValve.wrap("-"));
         } else {
            StringJoiner paramList = new StringJoiner(", ", "{", "}");
            paramList.setEmptyValue("-");
            Enumeration<String> params = request.getParameterNames();

            while (params.hasMoreElements()) {
               String paramName = params.nextElement();
               if (MEAccessLogValve.EXCLUDE_PARAMS.contains(paramName)) {
                  paramList.add(paramName + " : *****");
               } else {
                  paramList.add(this.urlEncode(paramName) + " : " + this.urlEncode(request.getParameter(paramName)));
               }
            }

            buf.append(paramList.toString());
         }
      }

      public void addElement(CharArrayWriter buf, Date date, Request request, Response response, long time) {
         if (request.getAttribute("com.adventnet.iam.security.SecurityLogRequestWrapper") != null) {
            SecurityLogRequestWrapper requestWrapper = (SecurityLogRequestWrapper)request.getAttribute("com.adventnet.iam.security.SecurityLogRequestWrapper");
            this.logRequestParam(buf, requestWrapper);
         } else {
            this.logRequestParam(buf, request);
         }
      }
   }

   protected static class StreamElement implements AccessLogElement {
      public void addElement(CharArrayWriter buf, Date date, Request request, Response response, long time) {
         if (request.getAttribute("com.adventnet.iam.security.SecurityLogRequestWrapper") != null) {
            SecurityLogRequestWrapper requestWrapper = (SecurityLogRequestWrapper)request.getAttribute("com.adventnet.iam.security.SecurityLogRequestWrapper");
            CharSequence streamContent = (CharSequence)requestWrapper.getAttribute("ACCESSLOG_STREAM_CONTENT");
            if (streamContent != null) {
               buf.append(streamContent);
               return;
            }
         }

         buf.append(ExtendedAccessLogValve.wrap("-"));
      }
   }
}

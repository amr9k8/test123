package javax.activation;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLConnection;

public class URLDataSource implements DataSource {
   private URL url = null;
   private URLConnection url_conn = null;

   public URLDataSource(URL var1) {
      this.url = var1;
   }

   public String getContentType() {
      String var1 = null;

      try {
         if (this.url_conn == null) {
            this.url_conn = this.url.openConnection();
         }
      } catch (IOException var2) {
      }

      if (this.url_conn != null) {
         var1 = this.url_conn.getContentType();
      }

      if (var1 == null) {
         var1 = "application/octet-stream";
      }

      return var1;
   }

   public InputStream getInputStream() throws IOException {
      return this.url.openStream();
   }

   public String getName() {
      return this.url.getFile();
   }

   public OutputStream getOutputStream() throws IOException {
      this.url_conn = this.url.openConnection();
      if (this.url_conn != null) {
         this.url_conn.setDoOutput(true);
         return this.url_conn.getOutputStream();
      } else {
         return null;
      }
   }

   public URL getURL() {
      return this.url;
   }
}

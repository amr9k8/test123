package javax.websocket;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Writer;
import java.nio.ByteBuffer;

public interface Encoder {
   void init(EndpointConfig var1);

   void destroy();

   public interface Binary<T> extends Encoder {
      ByteBuffer encode(T var1) throws EncodeException;
   }

   public interface BinaryStream<T> extends Encoder {
      void encode(T var1, OutputStream var2) throws EncodeException, IOException;
   }

   public interface Text<T> extends Encoder {
      String encode(T var1) throws EncodeException;
   }

   public interface TextStream<T> extends Encoder {
      void encode(T var1, Writer var2) throws EncodeException, IOException;
   }
}

import java.io.*;
public class LOIS extends ObjectInputStream {
 public LOIS(InputStream in) throws IOException { super(in); }
 protected ObjectStreamClass readClassDescriptor() throws IOException, ClassNotFoundException {
  ObjectStreamClass d=super.readClassDescriptor();
  try { Class<?> c=Class.forName(d.getName(),false,getClass().getClassLoader()); ObjectStreamClass l=ObjectStreamClass.lookup(c); if(l!=null && l.getSerialVersionUID()!=d.getSerialVersionUID()) return l; } catch(ClassNotFoundException e){}
  return d; } }

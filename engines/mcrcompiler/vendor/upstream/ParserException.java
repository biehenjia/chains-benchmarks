package mcrcompiler;

/** ParserException class can be used to generate custom exceptions.
  * @author Vassily A. Mitrofanov
  * @version 1.0
  * @see Exception
  */

public class ParserException extends Exception {

 /**
   * This is a default constructor of ParserException class, which
   * initializes exception information with default value.
   */
 public ParserException() {
  super("Unknown Parser Error ...");
 }

 /**
   * This is a constructor of ParserException class, which initializes
   * exception information with user's value.
   * @param Info Additional information about exception.
   */
 public ParserException(String Info) {
  super(Info);
 }

 /**
   * This method allows you to get string representation of exception.
   * @return String representation of exception.
   */
 public String toString() {
  return "Parser Exception : "+super.getMessage();
 }
}
package mcrcompiler;

/**
 * <p>Title: MCR Compiler</p>
 *
 * <p>Description: Multidimensional Chains of Recurrency Compiler</p>
 *
 * <p>Copyright: Copyright (c) 2003 University of Waterloo</p>
 *
 * <p>Company: University of Waterloo</p>
 *
 * @author Eugene Zima, Alexei Karpenko
 * @version 1.0
 */

import java.math.BigInteger;
import net.sourceforge.interval.ia_math.RealInterval;

public class CRNumBigInteger implements CRNum {
  private BigInteger nNumber = new BigInteger("0");

  public Object clone() {
    CRNumBigInteger n = new CRNumBigInteger();
    n.nNumber = nNumber;
    return n;
  }

  public CRNumBigInteger() {
  }

  public CRNumBigInteger(String s) {
    nNumber = new BigInteger(s);
  }

  public CRNumBigInteger(int n) {
    nNumber = new BigInteger(Integer.toString(n));
  }

  public CRNumBigInteger(long n) {
    nNumber = new BigInteger(Long.toString(n));
  }

  public CRNumBigInteger(float n) {
    nNumber = new BigInteger(Long.toString((long) n));
  }

  public CRNumBigInteger(double n) {
    nNumber = new BigInteger(Long.toString((long) n));
  }

  public static CRNum ZERO = new CRNumBigInteger("0");
  public static CRNum ONE = new CRNumBigInteger("1");
  public static CRNum NEG_ONE = new CRNumBigInteger("-1");

  public static boolean isNumeric(String s) {
    if(s == "")
      return false;
    if(s.charAt(0) == '-' || s.charAt(0) == '+')
      s = s.substring(1);

    for(int i = 0; i < s.length(); i++) {
      if(!Character.isDigit(s.charAt(i)))
        return false;
    }

    return true;
  }

  public CRNum add(CRNum n) {
    CRNumBigInteger result = new CRNumBigInteger();
    result.nNumber = nNumber.add(((CRNumBigInteger) n).nNumber);
    return result;
  }

  public CRNum subtract(CRNum n) {
    CRNumBigInteger result = new CRNumBigInteger();
    result.nNumber = nNumber.subtract(((CRNumBigInteger) n).nNumber);
    return result;
  }

  public CRNum multiply(CRNum x) {
    CRNumBigInteger result = new CRNumBigInteger();
    result.nNumber = nNumber.multiply(((CRNumBigInteger) x).nNumber);
    return result;
  }

  public CRNum divide(CRNum x) {
    CRNumBigInteger result = new CRNumBigInteger();
    result.nNumber = nNumber.divide(((CRNumBigInteger) x).nNumber);
    return result;
  }

  public CRNum remainder(CRNum x) {
    CRNumBigInteger result = new CRNumBigInteger();
    result.nNumber = nNumber.remainder(((CRNumBigInteger) x).nNumber);
    return result;
  }

  public CRNum pow(CRNum e) {
    CRNumBigInteger result = new CRNumBigInteger();
    result.nNumber = nNumber.pow(((CRNumBigInteger) e).nNumber.intValue());
    return result;
  }

  public CRNum exp() {
    System.err.println("CRNum.exp() not implemented!");
    return ZERO;
  }

  public CRNum log() {
    System.err.println("CRNum.log() not implemented!");
    return ZERO;
  }

  public CRNum sin() {
    System.err.println("CRNum.sin() not implemented!");
    return ZERO;
  }

  public CRNum cos() {
    System.err.println("CRNum.cos() not implemented!");
    return ZERO;
  }

  public CRNum tan() {
    System.err.println("CRNum.tan() not implemented!");
    return ONE;
  }

  public CRNum ctg() {
    return (new CRNumBigInteger("1")).divide(tan());
  }

  public boolean equals(Object obj) {
    if(!(obj instanceof CRNumBigInteger))
      return false;
    else
      return nNumber == ((CRNumBigInteger) obj).nNumber;
  }

  public int compareTo(Object o) {
    CRNumBigInteger n = (CRNumBigInteger) o;
    return nNumber.compareTo(n.nNumber);
  }

  public String toString() {
    return nNumber.toString();
  }

  public int intValue() {
    return nNumber.intValue();
  }

  public long longValue() {
    return nNumber.longValue();
  }

  public float floatValue() {
    return nNumber.floatValue();
  }

  public double doubleValue() {
    return nNumber.doubleValue();
  }
  public RealInterval intervalValue() {
		return null;
  }
}

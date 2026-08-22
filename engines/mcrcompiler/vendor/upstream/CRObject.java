package mcrcompiler;

public class CRObject {

  public static final int Addition = 1001;
  public static final int Subtraction = 1002;
  public static final int Multiplication = 1003;
  public static final int Division = 1004;

  public static final int Sin = 1010;
  public static final int Cos = 1011;
  public static final int Tg = 1012;
  public static final int Ctg = 1013;

  public static final int Power = 1020;
  public static final int Ln = 1021;
  public static final int Exp = 1022;

  int iVarIndex; /* variable index refers to the table of variables */

  int iLength;
  CRObject rOperands[]; /* array of pointers to the operands */
  CRNum dFastValues[]; /* array of rOperands values for fast computation */
  boolean bNotNumber[];
  boolean bInited = false;

  CRNum dValue;

  Class myNumClass;
  static CRNum ZERO;
  static CRNum ONE;
  static CRNum NEG_ONE;

  CRObject(Class numClass) {
    myNumClass = numClass;
    ZERO = CRNumFactory.var(myNumClass, "ZERO");
    ONE = CRNumFactory.var(myNumClass, "ONE");
    NEG_ONE = CRNumFactory.var(myNumClass, "NEG_ONE");
    dFastValues = null;
  }

  CRObject(Class numClass, int _iVarIndex) /* constructs elementary CRPureSum for specified variable */ {
    this(numClass);
    iVarIndex = _iVarIndex;
    dFastValues = null;
  }

  public String getResult() {
    return "real";
  }

  /*
   CRObject(int _iVarIndex,int _iLength, CRObject _rOperands) {
           iVarIndex = _iVarIndex;
    iLength = _iLength;
    rOperands = _rOperands;
    // May be we should compute dFastValues here?
    dFastValues = null;
   }
   */

  CRObject(CRObject _ob) {
    iVarIndex = _ob.getVarIndex();
    iLength = _ob.getLength();
    rOperands = new CRObject[iLength];
    dFastValues = null;
    for(int i = 0; i < iLength; i++) {
      rOperands[i] = _ob.getOperand(i).Copy();
    }
  }

  CRObject Copy() {
    return null;
  }

  boolean isNotNumber() {
    return false;
  }

  public String toString() {
    String sResult = "(" + String.valueOf(iVarIndex);
    for(int i = 0; i < iLength; i++) {
      sResult += ", " + rOperands[i].toString();
    }
    return sResult + ")";
  }

  /*
   {
    CRObject rNew = new CRObject();
    rNew.iVarIndex = getVarIndex();
    rNew.iLength = getLength();
    rNew.rOperands = new CRObject[iLength];
    for(int i=0;i<iLength;i++)
     rNew.rOperands[i] = rOperands[i].Copy();
    return rNew;
   }
   */
  int getLength() {
    return iLength;
  }

  void setInited(boolean subj) {
    bInited = subj;
  }

  void setLength(int _iLength) {
    iLength = _iLength;
  }

  int getVarIndex() {
    return iVarIndex;
  }

  void setVarIndex(int _iVarIndex) {
    iVarIndex = _iVarIndex;
  }

  CRObject getOperand(int i) {
    return rOperands[i];
  }

  CRObject[] getOperands() {
    return rOperands;
  }

  void setOperands(CRObject[] _rOperands) {
    rOperands = _rOperands;
  }

  void setFastValues(CRNum[] _dValues) {
    dFastValues = _dValues;
  }

  void setNotNumber(boolean[] _bNumber) {
    bNotNumber = _bNumber;
  }

  CRObject AddTo(CRObject _pAdd) throws CRException {
    return null;
  }

  CRObject MulTo(CRObject _pMul) throws CRException {
    return null;
  }

  CRObject InPower(CRObject _pPower) throws CRException {
    return null;
  }

  CRObject Ln() throws CRException {
    return null;
  }

  CRObject Exp() throws CRException {
    return null;
  }

  CRObject Trig(int arg) throws CRException {
    return null;
  }

  CRNum ValueOf() {
    if(dFastValues != null) {
      return dFastValues[0];
    } else {
      return ZERO;
    }
  }

  void Shift(int _iVarIndex) {
  };

  CRObject SelfSimplify() {
    return this;
  }

  CRNum Init() {
    bNotNumber = new boolean[iLength];
    dFastValues = new CRNum[iLength];
    for(int i = 0; i < iLength; i++) {
      dFastValues[i] = rOperands[i].Init();
      bNotNumber[i] = rOperands[i].isNotNumber();
    }
    bInited = true;
    return
    /*dFastValues[0];*/ ValueOf();
  }

  CRObject[] CorrectT(CRObject[] arg, int NewLength) {
    CRObject[] res;
    int i;
    CRObject n0, n1;

    n0 = new CRNumber(myNumClass, ZERO);
    n1 = new CRNumber(myNumClass, ONE);

    res = new CRObject[NewLength * 2];

    for(i = 0; i < arg.length / 2; i++) {
      res[i] = arg[i].Copy();
      res[i + NewLength] = arg[i + arg.length / 2].Copy();
    }

    for(i = arg.length / 2; i < NewLength; i++) {
      res[i] = n0.Copy();
      res[i + NewLength] = n1.Copy();
    }

    return res;
  }

  CRObject[] CorrectP(CRObject[] arg, int NewLength) {
    CRObject[] res;
    int i;
    CRObject n1;

    n1 = new CRNumber(myNumClass, ONE);

    res = new CRObject[NewLength];

    for(i = 0; i < arg.length; i++) {
      res[i] = arg[i].Copy();

    }
    for(i = arg.length; i < NewLength; i++) {
      res[i] = n1.Copy();

    }
    return res;
  }

}

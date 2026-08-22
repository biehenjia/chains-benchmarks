package mcrcompiler;

//
//
// CRVariable
//
//
class CRVariable {

  String Name;
  CRNum dStart;
  CRNum dStep;
  int iSteps;

  Class myNumClass;
  static CRNum ZERO;
  static CRNum ONE;
  static CRNum NEG_ONE;


  CRVariable(Class numClass) {
    myNumClass = numClass;
    ZERO = CRNumFactory.var(myNumClass, "ZERO");
    ONE = CRNumFactory.var(myNumClass, "ONE");
    NEG_ONE = CRNumFactory.var(myNumClass, "NEG_ONE");
    Name = "";
    dStart = ZERO;
    dStep = ZERO;
    iSteps = 0;
  }

  CRVariable(Class numClass, String _Name, CRNum _dStart, CRNum _dStep, int _iSteps) {
    this(numClass);
    Name = _Name;
    dStart = _dStart;
    dStep = _dStep;
    iSteps = _iSteps;
  }

  public String getName() {

    return Name;
  }

  public int getStepsNumber() {
    return iSteps;
  }

  public CRNum getStart() {
    return dStart;
  }

  public CRNum getStep() {
    return dStep;
  }
}

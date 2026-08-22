package mcrcompiler;

import java.util.*;

//
//
// InfixParser
//
//
final class Parser {

  final static int Lex_OBrace = 2000;
  final static int Lex_CBrace = 2001;
  final static int Lex_BPlus = 2002;
  final static int Lex_BMinus = 2003;
  final static int Lex_Times = 2004;
  final static int Lex_Div = 2005;
  final static int Lex_Power = 2006;
  final static int Lex_Sin = CRObject.Sin;
  final static int Lex_Cos = CRObject.Cos;
  final static int Lex_Tan = CRObject.Tg;
  final static int Lex_Cot = CRObject.Ctg;
  final static int Lex_Ln = 2011;
  final static int Lex_Exp = 2012;
  final static int Lex_UMinus = 2013;
  final static int Lex_Begin = 0;
  final static int Lex_NUM = 3000;
  final static int Lex_VAR = 4000;

  private CRTable crTable;

  private String Expression;

  private int Error;

  Class myNumClass;
  static CRNum ZERO;
  static CRNum ONE;
  static CRNum NEG_ONE;

  public Parser(Class numClass) { //We suppose that all indets are variables
    super();
    myNumClass = numClass;
    ZERO = CRNumFactory.var(myNumClass, "ZERO");
    ONE = CRNumFactory.var(myNumClass, "ONE");
    NEG_ONE = CRNumFactory.var(myNumClass, "NEG_ONE");

  }

  public void setCRTable(CRTable arg) {
    crTable = arg;
  }

  public void setExpression(String expression) {
    Expression = expression;
  }

  public CRObject execute() {
    CRObject TResult = null, FOper = null, SOper = null;
    CRVariable var;
    StringTokenizer sTokenizer;
    Stack ActionStack = new Stack();
    Stack ArgStack = new Stack();
    String lastToken;
    Integer fstOp;
    int lastLex;
    int pos;
    String lastNumber = "";
    boolean Interrupt = false;

    sTokenizer = new StringTokenizer(Expression, "()+-*/^", true);

    Error = 0; //Let's clear error

    lastLex = Lex_Begin; //Let's reset lastLex value to lexem of begin

    while((Error == 0) && (sTokenizer.hasMoreTokens())) {
      lastToken = sTokenizer.nextToken();

      if(lastToken.equals("(")) {
        if((lastLex != Lex_VAR)
           && (lastLex != Lex_NUM)
           && (lastLex != Lex_CBrace)) {
          lastLex = Lex_OBrace;
        } else {
          Error = 1; //wrong place for (
        }
      } else
      if(lastToken.equals(")")) {
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_CBrace;
        } else {
          Error = 1; //wrong place for )
        }
      } else
      if(lastToken.equals("+")) { //no unary + allowed
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_BPlus;
        } else {
          Error = 1; //wrong place for +
        }
      } else
      if(lastToken.equals("-")) {
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_BMinus;
        } else
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)) {
          lastLex = Lex_UMinus;
        } else {
          Error = 1; //wrong place for -
        }
      } else
      if(lastToken.equals("*")) {
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_Times;
        } else {
          Error = -1; //wrong place for *
        }
      } else
      if(lastToken.equals("/")) {
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_Div;
        } else {
          Error = -1; //wrong place for /
        }
      } else
      if(lastToken.equals("^")) {
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_Power;
        } else {
          Error = -1; //wrong place for *
        }
      } else
      if(lastToken.equals("sin")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Sin;
        } else {
          Error = -1; //wrong place for sin
        }
      } else
      if(lastToken.equals("cos")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Cos;
        } else {
          Error = -1; //wrong place for cos
        }
      } else
      if(lastToken.equals("tan")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Tan;
        } else {
          Error = -1; //wrong place for tan
        }
      } else
      if(lastToken.equals("cot")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Cot;
        } else {
          Error = -1; //wrong place for cot
        }
      } else
      if(lastToken.equals("ln")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Ln;
        } else {
          Error = -1; //wrong place for ln
        }
      } else
      if(lastToken.equals("exp")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Exp;
        } else {
          Error = -1; //wrong place for exp
        }
      } else { //Here we have to check if our token is indet or number
        if(CRNumFactory.isNumeric(myNumClass, lastToken)) {
          lastNumber = lastToken;
          lastLex = Lex_NUM;
        } else {
          lastLex = Lex_VAR; //if we have indet, we'll be here :)
        }
      }

      //System.out.println(lastLex + " ");
      //if(lastLex == Lex_NUM) System.out.println("lastNumber = " + lastNumber);
      
      if(Error == 0) {
        switch(lastLex) {
          case Lex_NUM:
            TResult = new CRNumber(myNumClass, CRNumFactory.newNum(myNumClass, lastNumber));
            ArgStack.push(TResult);
            break;
          case Lex_VAR:
            pos = crTable.found(lastToken);
            if(pos != -1) {
              var = crTable.get(pos);
              TResult = new CRPureSum(myNumClass, pos, var.getStart(), var.getStep());
              ArgStack.push(TResult);
            } else {
              Error = -1;
            }
            break;
          case Lex_BPlus:
          case Lex_BMinus:
          case Lex_Times:
          case Lex_Div:
          case Lex_Power:
          case Lex_Sin:
          case Lex_Cos:
          case Lex_Tan:
          case Lex_Cot:
          case Lex_Exp:
          case Lex_Ln:
          case Lex_OBrace:
          case Lex_CBrace:
          case Lex_UMinus:
            while(!ActionStack.empty()
                  && (enable((Integer) ActionStack.peek(), lastLex))
                  && (Error == 0)
                  && !Interrupt) {
              fstOp = (Integer) ActionStack.peek();
              switch(fstOp.intValue()) {
                case Lex_BPlus:
                  try {
                    SOper = (CRObject) ArgStack.pop();
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }

                  if(Error == 0) {
                    try {
                      if(FOper.getVarIndex() > SOper.getVarIndex()) {
                        TResult = FOper.AddTo(SOper);
                      } else {
                        TResult = SOper.AddTo(FOper);
                      }
                    } catch(CRException e) {
                      Error = -1;
                    }
                  }

                  if(Error == 0) {
                    ArgStack.push(TResult);
                    ActionStack.pop();
                  }

                  break;
                case Lex_BMinus:
                  try {
                    SOper = (CRObject) ArgStack.pop();
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }

                  if(Error == 0) {
                    try {
                      SOper = SOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                    } catch(CRException e) {
                      Error = -1;
                    }
                  }

                  if(Error == 0) {
                    try {
                      if(FOper.getVarIndex() > SOper.getVarIndex()) {
                        TResult = FOper.AddTo(SOper);
                      } else {
                        TResult = SOper.AddTo(FOper);
                      }
                    } catch(CRException e) {
                      Error = -1;
                    }
                  }

                  if(Error == 0) {
                    ArgStack.push(TResult);
                    ActionStack.pop();
                  }

                  break;
                case Lex_Times:
                  try {
                    SOper = (CRObject) ArgStack.pop();
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }

                  if(Error == 0) {
                    try {
                      if(FOper.getVarIndex() > SOper.getVarIndex()) {
                        TResult = FOper.MulTo(SOper);
                      } else {
                        TResult = SOper.MulTo(FOper);
                      }
                    } catch(CRException e) {
                      Error = -1;
                    }
                  }

                  if(Error == 0) {
                    ArgStack.push(TResult);
                    ActionStack.pop();
                  }

                  break;
                case Lex_Div:
                  try {
                    SOper = (CRObject) ArgStack.pop();
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }

                  if(Error == 0) {
                    try {
                      SOper = SOper.InPower(new CRNumber(myNumClass, NEG_ONE));
                    } catch(CRException e) {
                      Error = -1;
                    }
                  }

                  if(Error == 0) {
                    try {
                      if(FOper.getVarIndex() > SOper.getVarIndex()) {
                        TResult = FOper.MulTo(SOper);
                      } else {
                        TResult = SOper.MulTo(FOper);
                      }
                    } catch(CRException e) {
                      Error = -1;
                    }
                  }

                  if(Error == 0) {
                    ArgStack.push(TResult);
                    ActionStack.pop();
                  }

                  break;
                case Lex_Power:
                  try {
                    SOper = (CRObject) ArgStack.pop();
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }

                  if(Error == 0) {
                    try {
                      TResult = FOper.InPower(SOper);
                    } catch(CRException e) {
                      Error = -1;
                    }
                  }

                  if(Error == 0) {
                    ArgStack.push(TResult);
                    ActionStack.pop();
                  }

                  break;
                case Lex_Exp:
                  try {
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }

                  if(Error == 0) {
                    try {
                      TResult = FOper.Exp();
                    } catch(CRException e) {
                      Error = -1;
                    }
                  }

                  if(Error == 0) {
                    ArgStack.push(TResult);
                    ActionStack.pop();
                  }

                  break;
                case Lex_Ln:
                  try {
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }

                  if(Error == 0) {
                    try {
                      TResult = FOper.Ln();
                    } catch(CRException e) {
                      Error = -1;
                    }
                  }

                  if(Error == 0) {
                    ArgStack.push(TResult);
                    ActionStack.pop();
                  }

                  break;
                case Lex_Sin:
                case Lex_Cos:
                case Lex_Tan:
                case Lex_Cot:
                  try {
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }

                  if(Error == 0) {
                    try {
                      TResult = FOper.Trig(fstOp.intValue());
                    } catch(CRException e) {
                      Error = -1;
                    }
                  }

                  if(Error == 0) {
                    ArgStack.push(TResult);
                    ActionStack.pop();
                  }

                  break;
                case Lex_UMinus:
                  try {
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }

                  if(Error == 0) {
                    try {
                      TResult = FOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                    } catch(CRException e) {
                      Error = -1;
                    }
                  }

                  if(Error == 0) {
                    ArgStack.push(TResult);
                    ActionStack.pop();
                  }

                  break;
                case Lex_OBrace:
                  ActionStack.pop();
                  Interrupt = true;
                  break;
              } //switch(ActionType)
            } //while(Enable)
            if(!Interrupt && (Error == 0)) {
              ActionStack.push(new Integer(lastLex));
            }
            break;

          default:
            Error = -4; //wrong lexem
            break;
        } //main switch(lastLex)
      }
      Interrupt = false;
    } //end of parsing : error or end of expression
    //Now we have to "empty" stack ot operations
    while(!ActionStack.empty() && (Error == 0)) {
      fstOp = (Integer) ActionStack.pop();
      switch(fstOp.intValue()) {
        case Lex_BPlus:
          try {
            SOper = (CRObject) ArgStack.pop();
            FOper = (CRObject) ArgStack.pop();
          } catch(EmptyStackException e) {
            Error = -1;
          }

          if(Error == 0) {
            try {
              if(FOper.getVarIndex() > SOper.getVarIndex()) {
                TResult = FOper.AddTo(SOper);
              } else {
                TResult = SOper.AddTo(FOper);
              }
            } catch(CRException e) {
              Error = -1;
            }
          }

          if(Error == 0) {
            ArgStack.push(TResult);

          }
          break;
        case Lex_BMinus:
          try {
            SOper = (CRObject) ArgStack.pop();
            FOper = (CRObject) ArgStack.pop();
          } catch(EmptyStackException e) {
            Error = -1;
          }

          if(Error == 0) {
            try {
              SOper = SOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
            } catch(CRException e) {
              Error = -1;
            }
          }

          if(Error == 0) {
            try {
              if(FOper.getVarIndex() > SOper.getVarIndex()) {
                TResult = FOper.AddTo(SOper);
              } else {
                TResult = SOper.AddTo(FOper);
              }
            } catch(CRException e) {
              Error = -1;
            }
          }

          if(Error == 0) {
            ArgStack.push(TResult);

          }
          break;
        case Lex_Times:
          try {
            SOper = (CRObject) ArgStack.pop();
            FOper = (CRObject) ArgStack.pop();
          } catch(EmptyStackException e) {
            Error = -1;
          }

          if(Error == 0) {
            try {
              if(FOper.getVarIndex() > SOper.getVarIndex()) {
                TResult = FOper.MulTo(SOper);
              } else {
                TResult = SOper.MulTo(FOper);
              }
            } catch(CRException e) {
              Error = -1;
            }
          }

          if(Error == 0) {
            ArgStack.push(TResult);

          }
          break;
        case Lex_Div:
          try {
            SOper = (CRObject) ArgStack.pop();
            FOper = (CRObject) ArgStack.pop();
          } catch(EmptyStackException e) {
            Error = -1;
          }

          if(Error == 0) {
            try {
              SOper = SOper.InPower(new CRNumber(myNumClass, NEG_ONE));
            } catch(CRException e) {
              Error = -1;
            }
          }

          if(Error == 0) {
            try {
              if(FOper.getVarIndex() > SOper.getVarIndex()) {
                TResult = FOper.MulTo(SOper);
              } else {
                TResult = SOper.MulTo(FOper);
              }
            } catch(CRException e) {
              Error = -1;
            }
          }

          if(Error == 0) {
            ArgStack.push(TResult);

          }
          break;
        case Lex_Power:
          try {
            SOper = (CRObject) ArgStack.pop();
            FOper = (CRObject) ArgStack.pop();
          } catch(EmptyStackException e) {
            Error = -1;
          }

          if(Error == 0) {
            try {
              TResult = FOper.InPower(SOper);
            } catch(CRException e) {
              Error = -1;
            }
          }

          if(Error == 0) {
            ArgStack.push(TResult);

          }
          break;
        case Lex_Exp:
          try {
            FOper = (CRObject) ArgStack.pop();
          } catch(EmptyStackException e) {
            Error = -1;
          }

          if(Error == 0) {
            try {
              TResult = FOper.Exp();
            } catch(CRException e) {
              Error = -1;
            }
          }

          if(Error == 0) {
            ArgStack.push(TResult);

          }
          break;
        case Lex_Ln:
          try {
            FOper = (CRObject) ArgStack.pop();
          } catch(EmptyStackException e) {
            Error = -1;
          }

          if(Error == 0) {
            try {
              TResult = FOper.Ln();
            } catch(CRException e) {
              Error = -1;
            }
          }

          if(Error == 0) {
            ArgStack.push(TResult);

          }
          break;
        case Lex_Sin:
        case Lex_Cos:
        case Lex_Tan:
        case Lex_Cot:
          try {
            FOper = (CRObject) ArgStack.pop();
          } catch(EmptyStackException e) {
            Error = -1;
          }

          if(Error == 0) {
            try {
              TResult = FOper.Trig(fstOp.intValue());
            } catch(CRException e) {
              Error = -1;
            }
          }

          if(Error == 0) {
            ArgStack.push(TResult);

          }
          break;
        case Lex_UMinus:
          try {
            FOper = (CRObject) ArgStack.pop();
          } catch(EmptyStackException e) {
            Error = -1;
          }

          if(Error == 0) {
            try {
              TResult = FOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
            } catch(CRException e) {
              Error = -1;
            }
          }

          if(Error == 0) {
            ArgStack.push(TResult);

          }
          break;
        default:
          Error = -4;
          break;
      } //switch(ActionType)

    } //ïðîáóåì âûáðàòü âñå äî êîíöà
    
    if((Error == 0) && ActionStack.empty() && !ArgStack.empty()) {
      TResult = (CRObject) ArgStack.pop();

      try {
        ArgStack.peek();
      } catch(EmptyStackException e) {
        return TResult;
      }
      return null; //error in parsing
    } else {
      return null;
    }

  } //end of execute

  public CRObject[] executeVHDL(int parallel) {
    CRObject [] aTResult = new CRObject[parallel], temp = new CRObject[parallel];
    CRObject TResult = null, FOper = null, SOper = null;
    CRVariable var;
    StringTokenizer sTokenizer;
    Stack ActionStack = new Stack();
    Stack ArgStack = new Stack();
    String lastToken;
    Integer fstOp;
    int lastLex;
    int pos;
    String lastNumber = "";
    boolean Interrupt = false;

    sTokenizer = new StringTokenizer(Expression, "()+-*/^", true);

    Error = 0; //Let's clear error

    lastLex = Lex_Begin; //Let's reset lastLex value to lexem of begin

    while((Error == 0) && (sTokenizer.hasMoreTokens())) {
      lastToken = sTokenizer.nextToken();

      if(lastToken.equals("(")) {
        if((lastLex != Lex_VAR)
           && (lastLex != Lex_NUM)
           && (lastLex != Lex_CBrace)) {
          lastLex = Lex_OBrace;
        } else {
          Error = 1; //wrong place for (
        }
      } else
      if(lastToken.equals(")")) {
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_CBrace;
        } else {
          Error = 1; //wrong place for )
        }
      } else
      if(lastToken.equals("+")) { //no unary + allowed
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_BPlus;
        } else {
          Error = 1; //wrong place for +
        }
      } else
      if(lastToken.equals("-")) {
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_BMinus;
        } else
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)) {
          lastLex = Lex_UMinus;
        } else {
          Error = 1; //wrong place for -
        }
      } else
      if(lastToken.equals("*")) {
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_Times;
        } else {
          Error = -1; //wrong place for *
        }
      } else
      if(lastToken.equals("/")) {
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_Div;
        } else {
          Error = -1; //wrong place for /
        }
      } else
      if(lastToken.equals("^")) {
        if((lastLex == Lex_VAR)
           || (lastLex == Lex_NUM)
           || (lastLex == Lex_CBrace)) {
          lastLex = Lex_Power;
        } else {
          Error = -1; //wrong place for *
        }
      } else
      if(lastToken.equals("sin")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Sin;
        } else {
          Error = -1; //wrong place for sin
        }
      } else
      if(lastToken.equals("cos")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Cos;
        } else {
          Error = -1; //wrong place for cos
        }
      } else
      if(lastToken.equals("tan")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Tan;
        } else {
          Error = -1; //wrong place for tan
        }
      } else
      if(lastToken.equals("cot")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Cot;
        } else {
          Error = -1; //wrong place for cot
        }
      } else
      if(lastToken.equals("ln")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Ln;
        } else {
          Error = -1; //wrong place for ln
        }
      } else
      if(lastToken.equals("exp")) {
        if((lastLex == Lex_Begin)
           || (lastLex == Lex_OBrace)
           || (lastLex == Lex_BPlus)
           || (lastLex == Lex_BMinus)
           || (lastLex == Lex_UMinus)
           || (lastLex == Lex_Times)
           || (lastLex == Lex_Div)
           || (lastLex == Lex_Power)) {
          lastLex = Lex_Exp;
        } else {
          Error = -1; //wrong place for exp
        }
      } else { //Here we have to check if our token is indet or number
        if(CRNumFactory.isNumeric(myNumClass, lastToken)) {
          lastNumber = lastToken;
          lastLex = Lex_NUM;
        } else {
          lastLex = Lex_VAR; //if we have indet, we'll be here :)
        }
      }

      //System.out.println(lastLex + " ");
      //if(lastLex == Lex_NUM) System.out.println("lastNumber = " + lastNumber);

      if(Error == 0) {
        switch(lastLex) {
          case Lex_NUM:
            TResult = new CRNumber(myNumClass, CRNumFactory.newNum(myNumClass, lastNumber));
            ArgStack.push(TResult);
            break;
          case Lex_VAR:
                for (int i = parallel-1; i >= 0; i--) {
                pos = crTable.found(lastToken + i);
                if(pos != -1) {
                  var = crTable.get(pos);
                  TResult = new CRPureSum(myNumClass, pos/parallel, var.getStart(), var.getStep());
                  ArgStack.push(TResult);
                } else {
                  Error = -1;
                }
              }
            break;
          case Lex_BPlus:
          case Lex_BMinus:
          case Lex_Times:
          case Lex_Div:
          case Lex_Power:
          case Lex_Sin:
          case Lex_Cos:
          case Lex_Tan:
          case Lex_Cot:
          case Lex_Exp:
          case Lex_Ln:
          case Lex_OBrace:
          case Lex_CBrace:
          case Lex_UMinus:
            while(!ActionStack.empty()
                  && (enable((Integer) ActionStack.peek(), lastLex))
                  && (Error == 0)
                  && !Interrupt) {
              fstOp = (Integer) ActionStack.peek();
              if (parallel > 1) {
                  switch(fstOp.intValue()) {
                    case Lex_BPlus:
                      try {
                        SOper = (CRObject) ArgStack.pop();
                          FOper = (CRObject) ArgStack.pop();
                          if (SOper.getVarIndex() >= 0) {
                            temp[0] = SOper;
                            temp[1] = FOper;
                            for (int i = 2; i < parallel; i++) 
                                temp[i] = (CRObject) ArgStack.pop();
                            FOper = (CRObject) ArgStack.pop();
                            if (FOper.getVarIndex() >= 0) {
                                aTResult[0] = temp[0].AddTo(FOper);
                                for (int i = 1; i < parallel; i++)
                                    aTResult[i] = temp[i].AddTo((CRObject) ArgStack.pop());
                                  for (int i = parallel-1; i >= 0; i--)
                                      ArgStack.push(aTResult[i]);
                            } else {
                                for (int i = 0; i < parallel; i++) 
                                    aTResult[i] = temp[i].AddTo(FOper);
                                  for (int i = parallel-1; i >= 0; i--)
                                      ArgStack.push(aTResult[i]);
                            }
                        } else if (FOper.getVarIndex() >= 0) {
                              aTResult[0] = FOper.AddTo(SOper);
                                for (int i = 1; i < parallel; i++)
                                    aTResult[i] = ((CRObject) ArgStack.pop()).AddTo(SOper);
                                for (int i = parallel-1; i >= 0; i--)
                                    ArgStack.push(aTResult[i]);
                        } else {
                            if (FOper.getVarIndex() > SOper.getVarIndex())
                                  TResult = FOper.AddTo(SOper);
                              else
                                  TResult = SOper.AddTo(FOper);
                            ArgStack.push(TResult);
                         }
                      } catch(EmptyStackException e) {
                        Error = -1;
                      } catch(CRException e) {
                          Error = -1;
                      }
                      ActionStack.pop();
                      break;
                    case Lex_BMinus:
                        try {
                            SOper = (CRObject) ArgStack.pop();
                              FOper = (CRObject) ArgStack.pop();
                              if (SOper.getVarIndex() >= 0) { // right operand is a variable
                                temp[0] = SOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                                temp[1] = FOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                                for (int i = 2; i < parallel; i++) 
                                    temp[i] = ((CRObject) ArgStack.pop()).MulTo(new CRNumber(myNumClass, NEG_ONE));
                                FOper = (CRObject) ArgStack.pop();
                                if (FOper.getVarIndex() >= 0) {// both operands are variables
                                    aTResult[0] = temp[0].AddTo(FOper);
                                    for (int i = 1; i < parallel; i++)
                                        aTResult[i] = temp[i].AddTo((CRObject) ArgStack.pop());
                                      for (int i = parallel-1; i >= 0; i--)
                                          ArgStack.push(aTResult[i]);
                                } else { // left operand is a number
                                    for (int i = 0; i < parallel; i++) 
                                        aTResult[i] = temp[i].AddTo(FOper);
                                      for (int i = parallel-1; i >= 0; i--)
                                          ArgStack.push(aTResult[i]);
                                }
                            } else if (FOper.getVarIndex() >= 0) { // left operand is a variable, right operand is a number
                                SOper = SOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                                  aTResult[0] = FOper.AddTo(SOper);
                                    for (int i = 1; i < parallel; i++)
                                        aTResult[i] = ((CRObject) ArgStack.pop()).AddTo(SOper);
                                    for (int i = parallel-1; i >= 0; i--)
                                        ArgStack.push(aTResult[i]);
                            } else { // both operands are numbers
                                SOper = SOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                                  TResult = FOper.AddTo(SOper);
                                ArgStack.push(TResult);
                             }
                          } catch(EmptyStackException e) {
                            Error = -1;
                          } catch(CRException e) {
                              Error = -1;
                          }
                          ActionStack.pop();
    
                      break;
                    case Lex_Times:
                        try {
                            SOper = (CRObject) ArgStack.pop();
                              FOper = (CRObject) ArgStack.pop();
                              if (SOper.getVarIndex() >= 0) {
                                temp[0] = SOper;
                                temp[1] = FOper;
                                for (int i = 2; i < parallel; i++) 
                                    temp[i] = (CRObject) ArgStack.pop();
                                FOper = (CRObject) ArgStack.pop();
                                if (FOper.getVarIndex() >= 0) {
                                    aTResult[0] = temp[0].MulTo(FOper);
                                    for (int i = 1; i < parallel; i++)
                                        aTResult[i] = temp[i].MulTo((CRObject) ArgStack.pop());
                                      for (int i = parallel-1; i >= 0; i--)
                                          ArgStack.push(aTResult[i]);
                                } else {
                                    for (int i = 0; i < parallel; i++) 
                                        aTResult[i] = temp[i].MulTo(FOper);
                                      for (int i = parallel-1; i >= 0; i--)
                                          ArgStack.push(aTResult[i]);
                                }
                            } else if (FOper.getVarIndex() >= 0) {
                                  aTResult[0] = FOper.MulTo(SOper);
                                    for (int i = 1; i < parallel; i++)
                                        aTResult[i] = ((CRObject) ArgStack.pop()).MulTo(SOper);
                                    for (int i = parallel-1; i >= 0; i--)
                                        ArgStack.push(aTResult[i]);
                            } else {
                                if (FOper.getVarIndex() > SOper.getVarIndex())
                                      TResult = FOper.MulTo(SOper);
                                  else
                                      TResult = SOper.MulTo(FOper);
                                ArgStack.push(TResult);
                             }
                          } catch(EmptyStackException e) {
                            Error = -1;
                          } catch(CRException e) {
                              Error = -1;
                          }
                          ActionStack.pop();
                      break;
                    case Lex_Div:
                        try {
                            SOper = (CRObject) ArgStack.pop();
                              FOper = (CRObject) ArgStack.pop();
                              if (SOper.getVarIndex() >= 0) { // right operand is a variable
                                temp[0] = SOper.InPower(new CRNumber(myNumClass, NEG_ONE));
                                temp[1] = FOper.InPower(new CRNumber(myNumClass, NEG_ONE));
                                for (int i = 2; i < parallel; i++) 
                                    temp[i] = ((CRObject) ArgStack.pop()).InPower(new CRNumber(myNumClass, NEG_ONE));
                                FOper = (CRObject) ArgStack.pop();
                                if (FOper.getVarIndex() >= 0) { // both operands are variables
                                    aTResult[0] = temp[0].MulTo(FOper);
                                    for (int i = 1; i < parallel; i++)
                                        aTResult[i] = temp[i].MulTo((CRObject) ArgStack.pop());
                                      for (int i = parallel-1; i >= 0; i--)
                                          ArgStack.push(aTResult[i]);
                                } else { // left operand is a number
                                    for (int i = 0; i < parallel; i++) 
                                        aTResult[i] = temp[i].MulTo(FOper);
                                      for (int i = parallel-1; i >= 0; i--)
                                          ArgStack.push(aTResult[i]);
                                }
                            } else if (FOper.getVarIndex() >= 0) { // left operand is a variable, right operand is a number
                                SOper = SOper.InPower(new CRNumber(myNumClass, NEG_ONE));
                                  aTResult[0] = FOper.MulTo(SOper);
                                    for (int i = 1; i < parallel; i++)
                                        aTResult[i] = ((CRObject) ArgStack.pop()).MulTo(SOper);
                                    for (int i = parallel-1; i >= 0; i--)
                                        ArgStack.push(aTResult[i]);
                            } else { // both operands are number
                                SOper = SOper.InPower(new CRNumber(myNumClass, NEG_ONE));
                                TResult = FOper.MulTo(SOper);
                                ArgStack.push(TResult);
                             }
                          } catch(EmptyStackException e) {
                            Error = -1;
                          } catch(CRException e) {
                              Error = -1;
                          }
                          ActionStack.pop();
                          break;
                    case Lex_Power:
                        try {
                            SOper = (CRObject) ArgStack.pop();
                              FOper = (CRObject) ArgStack.pop();
                              if (SOper.getVarIndex() >= 0) {
                                temp[0] = SOper;
                                temp[1] = FOper;
                                for (int i = 2; i < parallel; i++) 
                                    temp[i] = (CRObject) ArgStack.pop();
                                FOper = (CRObject) ArgStack.pop();
                                if (FOper.getVarIndex() >= 0) {
                                    aTResult[0] = temp[0].InPower(FOper);
                                    for (int i = 1; i < parallel; i++)
                                        aTResult[i] = temp[i].InPower((CRObject) ArgStack.pop());
                                      for (int i = parallel-1; i >= 0; i--)
                                          ArgStack.push(aTResult[i]);
                                } else {
                                    for (int i = 0; i < parallel; i++) 
                                        aTResult[i] = temp[i].InPower(FOper);
                                      for (int i = parallel-1; i >= 0; i--)
                                          ArgStack.push(aTResult[i]);
                                }
                            } else if (FOper.getVarIndex() >= 0) {
                                  aTResult[0] = FOper.InPower(SOper);
                                    for (int i = 1; i < parallel; i++)
                                        aTResult[i] = ((CRObject) ArgStack.pop()).InPower(SOper);
                                    for (int i = parallel-1; i >= 0; i--)
                                        ArgStack.push(aTResult[i]);
                            } else {
                                if (FOper.getVarIndex() > SOper.getVarIndex())
                                      TResult = FOper.InPower(SOper);
                                  else
                                      TResult = SOper.InPower(FOper);
                                ArgStack.push(TResult);
                             }
                          } catch(EmptyStackException e) {
                            Error = -1;
                          } catch(CRException e) {
                              Error = -1;
                          }
                          ActionStack.pop();
    
                      break;
                    case Lex_Exp:
                      try {
                        FOper = (CRObject) ArgStack.pop();
                      } catch(EmptyStackException e) {
                        Error = -1;
                      }
    
                      if(Error == 0) {
                          try {
                                if(FOper.getVarIndex() >= 0) {
                                    aTResult[0] = FOper.Exp();
                                    for (int i = 1; i < parallel; i++)
                                        aTResult[i] = ((CRObject) ArgStack.pop()).Exp();
                                    for (int i = parallel-1; i >= 0; i--)
                                        ArgStack.push(aTResult[i]);
                              } else {
                                      TResult = FOper.Exp();
                                      ArgStack.push(TResult);
                              }
                          } catch(CRException e) {
                            Error = -1;
                          }
                        }
                        ActionStack.pop();
    
                      break;
                    case Lex_Ln:
                      try {
                        FOper = (CRObject) ArgStack.pop();
                      } catch(EmptyStackException e) {
                        Error = -1;
                      }
    
                      if(Error == 0) {
                          try {
                                if(FOper.getVarIndex() >= 0) {
                                    aTResult[0] = FOper.Ln();
                                    for (int i = 1; i < parallel; i++)
                                        aTResult[i] = ((CRObject) ArgStack.pop()).Ln();
                                    for (int i = parallel-1; i >= 0; i--)
                                        ArgStack.push(aTResult[i]);
                              } else {
                                      TResult = FOper.Ln();
                                      ArgStack.push(TResult);
                              }
                          } catch(CRException e) {
                            Error = -1;
                          }
                        }
                        ActionStack.pop();
    
                      break;
                    case Lex_Sin:
                    case Lex_Cos:
                    case Lex_Tan:
                    case Lex_Cot:
                        try {
                            FOper = (CRObject) ArgStack.pop();
                          } catch(EmptyStackException e) {
                            Error = -1;
                          }
    
                          if(Error == 0) {
                              try {
                                    if(FOper.getVarIndex() >= 0) {
                                        aTResult[0] = FOper.Trig(fstOp.intValue());
                                        for (int i = 1; i < parallel; i++)
                                            aTResult[i] = ((CRObject) ArgStack.pop()).Trig(fstOp.intValue());
                                        for (int i = parallel-1; i >= 0; i--)
                                            ArgStack.push(aTResult[i]);
                                  } else {
                                    TResult = FOper.Trig(fstOp.intValue());
                                          ArgStack.push(TResult);
                                  }
                              } catch(CRException e) {
                                Error = -1;
                              }
                            }
                            ActionStack.pop();
    
                      break;
                    case Lex_UMinus:
                        try {
                            FOper = (CRObject) ArgStack.pop();
                          } catch(EmptyStackException e) {
                            Error = -1;
                          }
    
                          if(Error == 0) {
                              try {
                                    if(FOper.getVarIndex() >= 0) {
                                        aTResult[0] = FOper.Trig(fstOp.intValue());
                                        for (int i = 1; i < parallel; i++)
                                            aTResult[i] = ((CRObject) ArgStack.pop()).MulTo(new CRNumber(myNumClass, NEG_ONE));
                                        for (int i = parallel-1; i >= 0; i--)
                                            ArgStack.push(aTResult[i]);
                                  } else {
                                          TResult = FOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                                          ArgStack.push(TResult);
                                  }
                              } catch(CRException e) {
                                Error = -1;
                              }
                            }
                            ActionStack.pop();
    
                      break;
                    case Lex_OBrace:
                      ActionStack.pop();
                      Interrupt = true;
                      break;
                  } //switch(ActionType)
              } else {
                  switch(fstOp.intValue()) {
                  case Lex_BPlus:
                    try {
                      SOper = (CRObject) ArgStack.pop();
                      FOper = (CRObject) ArgStack.pop();
                    } catch(EmptyStackException e) {
                      Error = -1;
                    }

                    if(Error == 0) {
                      try {
                        if(FOper.getVarIndex() > SOper.getVarIndex()) {
                          TResult = FOper.AddTo(SOper);
                        } else {
                          TResult = SOper.AddTo(FOper);
                        }
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }

                    if(Error == 0) {
                      ArgStack.push(TResult);
                      ActionStack.pop();
                    }

                    break;
                  case Lex_BMinus:
                    try {
                      SOper = (CRObject) ArgStack.pop();
                      FOper = (CRObject) ArgStack.pop();
                    } catch(EmptyStackException e) {
                      Error = -1;
                    }

                    if(Error == 0) {
                      try {
                          SOper = SOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }

                    if(Error == 0) {
                      try {
                          if(FOper.getVarIndex() > SOper.getVarIndex()) {
                              TResult = FOper.AddTo(SOper);
                            } else {
                              TResult = SOper.AddTo(FOper);
                            }
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }

                    if(Error == 0) {
                      ArgStack.push(TResult);
                      ActionStack.pop();
                    }

                    break;
                  case Lex_Times:
                    try {
                      SOper = (CRObject) ArgStack.pop();
                      FOper = (CRObject) ArgStack.pop();
                    } catch(EmptyStackException e) {
                      Error = -1;
                    }

                    if(Error == 0) {
                      try {
                        if(FOper.getVarIndex() > SOper.getVarIndex()) {
                          TResult = FOper.MulTo(SOper);
                        } else {
                          TResult = SOper.MulTo(FOper);
                        }
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }

                    if(Error == 0) {
                      ArgStack.push(TResult);
                      ActionStack.pop();
                    }

                    break;
                  case Lex_Div:
                    try {
                      SOper = (CRObject) ArgStack.pop();
                      FOper = (CRObject) ArgStack.pop();
                    } catch(EmptyStackException e) {
                      Error = -1;
                    }

                    if(Error == 0) {
                      try {
                          SOper = SOper.InPower(new CRNumber(myNumClass, NEG_ONE));
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }

                    if(Error == 0) {
                      try {
                          if(FOper.getVarIndex() > SOper.getVarIndex()) {
                              TResult = FOper.MulTo(SOper);
                            } else {
                              TResult = SOper.MulTo(FOper);
                            }
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }

                    if(Error == 0) {
                      ArgStack.push(TResult);
                      ActionStack.pop();
                    }

                    break;
                  case Lex_Power:
                    try {
                      SOper = (CRObject) ArgStack.pop();
                      FOper = (CRObject) ArgStack.pop();
                    } catch(EmptyStackException e) {
                      Error = -1;
                    }

                    if(Error == 0) {
                      try {
                        TResult = FOper.InPower(SOper);
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }

                    if(Error == 0) {
                      ArgStack.push(TResult);
                      ActionStack.pop();
                    }

                    break;
                  case Lex_Exp:
                    try {
                      FOper = (CRObject) ArgStack.pop();
                    } catch(EmptyStackException e) {
                      Error = -1;
                    }

                    if(Error == 0) {
                      try {
                        TResult = FOper.Exp();
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }

                    if(Error == 0) {
                      ArgStack.push(TResult);
                      ActionStack.pop();
                    }

                    break;
                  case Lex_Ln:
                    try {
                      FOper = (CRObject) ArgStack.pop();
                    } catch(EmptyStackException e) {
                      Error = -1;
                    }

                    if(Error == 0) {
                      try {
                        TResult = FOper.Ln();
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }

                    if(Error == 0) {
                      ArgStack.push(TResult);
                      ActionStack.pop();
                    }

                    break;
                  case Lex_Sin:
                  case Lex_Cos:
                  case Lex_Tan:
                  case Lex_Cot:
                    try {
                      FOper = (CRObject) ArgStack.pop();
                    } catch(EmptyStackException e) {
                      Error = -1;
                    }

                    if(Error == 0) {
                      try {
                        TResult = FOper.Trig(fstOp.intValue());
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }

                    if(Error == 0) {
                      ArgStack.push(TResult);
                      ActionStack.pop();
                    }

                    break;
                  case Lex_UMinus:
                    try {
                      FOper = (CRObject) ArgStack.pop();
                    } catch(EmptyStackException e) {
                      Error = -1;
                    }

                    if(Error == 0) {
                      try {
                        TResult = FOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }

                    if(Error == 0) {
                      ArgStack.push(TResult);
                      ActionStack.pop();
                    }

                    break;
                  case Lex_OBrace:
                    ActionStack.pop();
                    Interrupt = true;
                    break;
                }
              }
            } //while(Enable)
            if(!Interrupt && (Error == 0)) {
                //for (int i = 0; i < parallel; i++)
                    ActionStack.push(new Integer(lastLex));
            }
            break;

          default:
            Error = -4; //wrong lexem
            break;
        } //main switch(lastLex)
      }
      Interrupt = false;
    } //end of parsing : error or end of expression
    //Now we have to "empty" stack ot operations
    while(!ActionStack.empty() && (Error == 0)) {
      fstOp = (Integer) ActionStack.pop();
      if (parallel > 1) {
          switch(fstOp.intValue()) {
            case Lex_BPlus:
                try {
                    SOper = (CRObject) ArgStack.pop();
                        FOper = (CRObject) ArgStack.pop();
                        if (SOper.getVarIndex() >= 0) {
                        temp[0] = SOper;
                        temp[1] = FOper;
                        for (int i = 2; i < parallel; i++) 
                            temp[i] = (CRObject) ArgStack.pop();
                        FOper = (CRObject) ArgStack.pop();
                        if (FOper.getVarIndex() >= 0) {
                            aTResult[0] = temp[0].AddTo(FOper);
                            for (int i = 1; i < parallel; i++)
                                aTResult[i] = temp[i].AddTo((CRObject) ArgStack.pop());
                              for (int i = parallel-1; i >= 0; i--)
                                  ArgStack.push(aTResult[i]);
                        } else {
                            for (int i = 0; i < parallel; i++) 
                                aTResult[i] = temp[i].AddTo(FOper);
                              for (int i = parallel-1; i >= 0; i--)
                                  ArgStack.push(aTResult[i]);
                        }
                    } else if (FOper.getVarIndex() >= 0) {
                          aTResult[0] = FOper.AddTo(SOper);
                            for (int i = 1; i < parallel; i++)
                                aTResult[i] = ((CRObject) ArgStack.pop()).AddTo(SOper);
                            for (int i = parallel-1; i >= 0; i--)
                                ArgStack.push(aTResult[i]);
                    } else {
                        if (FOper.getVarIndex() > SOper.getVarIndex())
                              TResult = FOper.AddTo(SOper);
                          else
                              TResult = SOper.AddTo(FOper);
                        ArgStack.push(TResult);
                     }
                  } catch(EmptyStackException e) {
                    Error = -1;
                  } catch(CRException e) {
                      Error = -1;
                  }
              break;
            case Lex_BMinus:
                try {
                    SOper = (CRObject) ArgStack.pop();
                      FOper = (CRObject) ArgStack.pop();
                      if (SOper.getVarIndex() >= 0) { // right operand is a variable
                        temp[0] = SOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                        temp[1] = FOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                        for (int i = 2; i < parallel; i++) 
                            temp[i] = ((CRObject) ArgStack.pop()).MulTo(new CRNumber(myNumClass, NEG_ONE));
                        FOper = (CRObject) ArgStack.pop();
                        if (FOper.getVarIndex() >= 0) {// both operands are variables
                            aTResult[0] = temp[0].AddTo(FOper);
                            for (int i = 1; i < parallel; i++)
                                aTResult[i] = temp[i].AddTo((CRObject) ArgStack.pop());
                              for (int i = parallel-1; i >= 0; i--)
                                  ArgStack.push(aTResult[i]);
                        } else { // left operand is a number
                            for (int i = 0; i < parallel; i++) 
                                aTResult[i] = temp[i].AddTo(FOper);
                              for (int i = parallel-1; i >= 0; i--)
                                  ArgStack.push(aTResult[i]);
                        }
                    } else if (FOper.getVarIndex() >= 0) { // left operand is a variable, right operand is a number
                        SOper = SOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                          aTResult[0] = FOper.AddTo(SOper);
                            for (int i = 1; i < parallel; i++)
                                aTResult[i] = ((CRObject) ArgStack.pop()).AddTo(SOper);
                            for (int i = parallel-1; i >= 0; i--)
                                ArgStack.push(aTResult[i]);
                    } else { // both operands are numbers
                        SOper = SOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                          TResult = FOper.AddTo(SOper);
                        ArgStack.push(TResult);
                     }
                  } catch(EmptyStackException e) {
                    Error = -1;
                  } catch(CRException e) {
                      Error = -1;
                  }
              break;
            case Lex_Times:
                try {
                    SOper = (CRObject) ArgStack.pop();
                        FOper = (CRObject) ArgStack.pop();
                        if (SOper.getVarIndex() >= 0) {
                        temp[0] = SOper;
                        temp[1] = FOper;
                        for (int i = 2; i < parallel; i++) 
                            temp[i] = (CRObject) ArgStack.pop();
                        FOper = (CRObject) ArgStack.pop();
                        if (FOper.getVarIndex() >= 0) {
                            aTResult[0] = temp[0].MulTo(FOper);
                            for (int i = 1; i < parallel; i++)
                                aTResult[i] = temp[i].MulTo((CRObject) ArgStack.pop());
                              for (int i = parallel-1; i >= 0; i--)
                                  ArgStack.push(aTResult[i]);
                        } else {
                            for (int i = 0; i < parallel; i++) 
                                aTResult[i] = temp[i].MulTo(FOper);
                              for (int i = parallel-1; i >= 0; i--)
                                  ArgStack.push(aTResult[i]);
                        }
                    } else if (FOper.getVarIndex() >= 0) {
                          aTResult[0] = FOper.MulTo(SOper);
                            for (int i = 1; i < parallel; i++)
                                aTResult[i] = ((CRObject) ArgStack.pop()).MulTo(SOper);
                            for (int i = parallel-1; i >= 0; i--)
                                ArgStack.push(aTResult[i]);
                    } else {
                        if (FOper.getVarIndex() > SOper.getVarIndex())
                              TResult = FOper.MulTo(SOper);
                          else
                              TResult = SOper.MulTo(FOper);
                        ArgStack.push(TResult);
                     }
                  } catch(EmptyStackException e) {
                    Error = -1;
                  } catch(CRException e) {
                      Error = -1;
                  }
              break;
            case Lex_Div:
                try {
                    SOper = (CRObject) ArgStack.pop();
                      FOper = (CRObject) ArgStack.pop();
                      if (SOper.getVarIndex() >= 0) { // right operand is a variable
                        temp[0] = SOper.InPower(new CRNumber(myNumClass, NEG_ONE));
                        temp[1] = FOper.InPower(new CRNumber(myNumClass, NEG_ONE));
                        for (int i = 2; i < parallel; i++) 
                            temp[i] = ((CRObject) ArgStack.pop()).InPower(new CRNumber(myNumClass, NEG_ONE));
                        FOper = (CRObject) ArgStack.pop();
                        if (FOper.getVarIndex() >= 0) { // both operands are variables
                            aTResult[0] = temp[0].MulTo(FOper);
                            for (int i = 1; i < parallel; i++)
                                aTResult[i] = temp[i].MulTo((CRObject) ArgStack.pop());
                              for (int i = parallel-1; i >= 0; i--)
                                  ArgStack.push(aTResult[i]);
                        } else { // left operand is a number
                            for (int i = 0; i < parallel; i++) 
                                aTResult[i] = temp[i].MulTo(FOper);
                              for (int i = parallel-1; i >= 0; i--)
                                  ArgStack.push(aTResult[i]);
                        }
                    } else if (FOper.getVarIndex() >= 0) { // left operand is a variable, right operand is a number
                        SOper = SOper.InPower(new CRNumber(myNumClass, NEG_ONE));
                          aTResult[0] = FOper.MulTo(SOper);
                            for (int i = 1; i < parallel; i++)
                                aTResult[i] = ((CRObject) ArgStack.pop()).MulTo(SOper);
                            for (int i = parallel-1; i >= 0; i--)
                                ArgStack.push(aTResult[i]);
                    } else { // both operands are number
                        SOper = SOper.InPower(new CRNumber(myNumClass, NEG_ONE));
                        TResult = FOper.MulTo(SOper);
                        ArgStack.push(TResult);
                     }
                  } catch(EmptyStackException e) {
                    Error = -1;
                  } catch(CRException e) {
                      Error = -1;
                  }
              break;
            case Lex_Power:
                try {
                    SOper = (CRObject) ArgStack.pop();
                        FOper = (CRObject) ArgStack.pop();
                        if (SOper.getVarIndex() >= 0) {
                        temp[0] = SOper;
                        temp[1] = FOper;
                        for (int i = 2; i < parallel; i++) 
                            temp[i] = (CRObject) ArgStack.pop();
                        FOper = (CRObject) ArgStack.pop();
                        if (FOper.getVarIndex() >= 0) {
                            aTResult[0] = temp[0].InPower(FOper);
                            for (int i = 1; i < parallel; i++)
                                aTResult[i] = temp[i].InPower((CRObject) ArgStack.pop());
                              for (int i = parallel-1; i >= 0; i--)
                                  ArgStack.push(aTResult[i]);
                        } else {
                            for (int i = 0; i < parallel; i++) 
                                aTResult[i] = temp[i].InPower(FOper);
                              for (int i = parallel-1; i >= 0; i--)
                                  ArgStack.push(aTResult[i]);
                        }
                    } else if (FOper.getVarIndex() >= 0) {
                          aTResult[0] = FOper.InPower(SOper);
                            for (int i = 1; i < parallel; i++)
                                aTResult[i] = ((CRObject) ArgStack.pop()).InPower(SOper);
                            for (int i = parallel-1; i >= 0; i--)
                                ArgStack.push(aTResult[i]);
                    } else {
                        if (FOper.getVarIndex() > SOper.getVarIndex())
                              TResult = FOper.InPower(SOper);
                          else
                              TResult = SOper.InPower(FOper);
                        ArgStack.push(TResult);
                     }
                  } catch(EmptyStackException e) {
                    Error = -1;
                  } catch(CRException e) {
                      Error = -1;
                  }
              break;
            case Lex_Exp:
                try {
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }
    
                  if(Error == 0) {
                      try {
                            if(FOper.getVarIndex() >= 0) {
                                aTResult[0] = FOper.Exp();
                                for (int i = 1; i < parallel; i++)
                                    aTResult[i] = ((CRObject) ArgStack.pop()).Exp();
                                for (int i = parallel-1; i >= 0; i--)
                                    ArgStack.push(aTResult[i]);
                          } else {
                            TResult = FOper.Exp();
                                  ArgStack.push(TResult);
                          }
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }
              break;
            case Lex_Ln:
                try {
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }
    
                  if(Error == 0) {
                      try {
                            if(FOper.getVarIndex() >= 0) {
                                aTResult[0] = FOper.Ln();
                                for (int i = 1; i < parallel; i++)
                                    aTResult[i] = ((CRObject) ArgStack.pop()).Ln();
                                for (int i = parallel-1; i >= 0; i--)
                                    ArgStack.push(aTResult[i]);
                          } else {
                                  TResult = FOper.Ln();
                                  ArgStack.push(TResult);
                          }
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }
              break;
            case Lex_Sin:
            case Lex_Cos:
            case Lex_Tan:
            case Lex_Cot:
                try {
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }
    
                  if(Error == 0) {
                      try {
                            if(FOper.getVarIndex() >= 0) {
                                aTResult[0] = FOper.Trig(fstOp.intValue());
                                for (int i = 1; i < parallel; i++)
                                    aTResult[i] = ((CRObject) ArgStack.pop()).Trig(fstOp.intValue());
                                for (int i = parallel-1; i >= 0; i--)
                                    ArgStack.push(aTResult[i]);
                          } else {
                            TResult = FOper.Trig(fstOp.intValue());
                              ArgStack.push(TResult);
                          }
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }
              break;
            case Lex_UMinus:
                try {
                    FOper = (CRObject) ArgStack.pop();
                  } catch(EmptyStackException e) {
                    Error = -1;
                  }
    
                  if(Error == 0) {
                      try {
                            if(FOper.getVarIndex() >= 0) {
                                aTResult[0] = FOper.Trig(fstOp.intValue());
                                for (int i = 1; i < parallel; i++)
                                    aTResult[i] = ((CRObject) ArgStack.pop()).MulTo(new CRNumber(myNumClass, NEG_ONE));
                                for (int i = parallel-1; i >= 0; i--)
                                    ArgStack.push(aTResult[i]);
                          } else {
                                  TResult = FOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
                                  ArgStack.push(TResult);
                          }
                      } catch(CRException e) {
                        Error = -1;
                      }
                    }
              break;
            default:
              Error = -4;
              break;
          } //switch(ActionType)
      } else {
          switch(fstOp.intValue()) {
          case Lex_BPlus:
            try {
              SOper = (CRObject) ArgStack.pop();
              FOper = (CRObject) ArgStack.pop();
            } catch(EmptyStackException e) {
              Error = -1;
            }

            if(Error == 0) {
              try {
                if(FOper.getVarIndex() > SOper.getVarIndex()) {
                  TResult = FOper.AddTo(SOper);
                } else {
                  TResult = SOper.AddTo(FOper);
                }
              } catch(CRException e) {
                Error = -1;
              }
            }

            if(Error == 0) {
              ArgStack.push(TResult);

            }
            break;
          case Lex_BMinus:
            try {
              SOper = (CRObject) ArgStack.pop();
              FOper = (CRObject) ArgStack.pop();
            } catch(EmptyStackException e) {
              Error = -1;
            }

            if(Error == 0) {
              try {
                 SOper = SOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
              } catch(CRException e) {
                Error = -1;
              }
            }

            if(Error == 0) {
              try {
                  if(FOper.getVarIndex() > SOper.getVarIndex()) {
                      TResult = FOper.AddTo(SOper);
                    } else {
                      TResult = SOper.AddTo(FOper);
                    }
              } catch(CRException e) {
                Error = -1;
              }
            }

            if(Error == 0) {
              ArgStack.push(TResult);

            }
            break;
          case Lex_Times:
            try {
              SOper = (CRObject) ArgStack.pop();
              FOper = (CRObject) ArgStack.pop();
            } catch(EmptyStackException e) {
              Error = -1;
            }

            if(Error == 0) {
              try {
                if(FOper.getVarIndex() > SOper.getVarIndex()) {
                  TResult = FOper.MulTo(SOper);
                } else {
                  TResult = SOper.MulTo(FOper);
                }
              } catch(CRException e) {
                Error = -1;
              }
            }

            if(Error == 0) {
              ArgStack.push(TResult);

            }
            break;
          case Lex_Div:
            try {
              SOper = (CRObject) ArgStack.pop();
              FOper = (CRObject) ArgStack.pop();
            } catch(EmptyStackException e) {
              Error = -1;
            }

            if(Error == 0) {
              try {
                SOper = SOper.InPower(new CRNumber(myNumClass, NEG_ONE));
              } catch(CRException e) {
                Error = -1;
              }
            }

            if(Error == 0) {
              try {
                  if(FOper.getVarIndex() > SOper.getVarIndex()) {
                      TResult = FOper.MulTo(SOper);
                    } else {
                      TResult = SOper.MulTo(FOper);
                    }
              } catch(CRException e) {
                Error = -1;
              }
            }

            if(Error == 0) {
              ArgStack.push(TResult);

            }
            break;
          case Lex_Power:
            try {
              SOper = (CRObject) ArgStack.pop();
              FOper = (CRObject) ArgStack.pop();
            } catch(EmptyStackException e) {
              Error = -1;
            }

            if(Error == 0) {
              try {
                TResult = FOper.InPower(SOper);
              } catch(CRException e) {
                Error = -1;
              }
            }

            if(Error == 0) {
              ArgStack.push(TResult);

            }
            break;
          case Lex_Exp:
            try {
              FOper = (CRObject) ArgStack.pop();
            } catch(EmptyStackException e) {
              Error = -1;
            }

            if(Error == 0) {
              try {
                TResult = FOper.Exp();
              } catch(CRException e) {
                Error = -1;
              }
            }

            if(Error == 0) {
              ArgStack.push(TResult);

            }
            break;
          case Lex_Ln:
            try {
              FOper = (CRObject) ArgStack.pop();
            } catch(EmptyStackException e) {
              Error = -1;
            }

            if(Error == 0) {
              try {
                TResult = FOper.Ln();
              } catch(CRException e) {
                Error = -1;
              }
            }

            if(Error == 0) {
              ArgStack.push(TResult);

            }
            break;
          case Lex_Sin:
          case Lex_Cos:
          case Lex_Tan:
          case Lex_Cot:
            try {
              FOper = (CRObject) ArgStack.pop();
            } catch(EmptyStackException e) {
              Error = -1;
            }

            if(Error == 0) {
              try {
                TResult = FOper.Trig(fstOp.intValue());
              } catch(CRException e) {
                Error = -1;
              }
            }

            if(Error == 0) {
              ArgStack.push(TResult);

            }
            break;
          case Lex_UMinus:
            try {
              FOper = (CRObject) ArgStack.pop();
            } catch(EmptyStackException e) {
              Error = -1;
            }

            if(Error == 0) {
              try {
                TResult = FOper.MulTo(new CRNumber(myNumClass, NEG_ONE));
              } catch(CRException e) {
                Error = -1;
              }
            }

            if(Error == 0) {
              ArgStack.push(TResult);

            }
            break;
          default:
            Error = -4;
            break;
        }
      }
    } //

    if((Error == 0) && ActionStack.empty() && !ArgStack.empty()) {
        for (int i = 0; i < parallel; i++)
            aTResult[i] = (CRObject) ArgStack.pop();

      try {
        ArgStack.peek();
      } catch(EmptyStackException e) {
        return aTResult;
      }
      return null; //error in parsing
    } else {
      return null;
    }

  } //end of executeVHDL

  boolean enable(Integer ItopStack, int currLex) {
    int topStack = ItopStack.intValue();
    switch(currLex) {
      case Lex_BPlus:
      case Lex_BMinus:
        switch(topStack) {
          case Lex_OBrace:
            return false;
          default:
            return true;
        }
      case Lex_Times:
      case Lex_Div:
        switch(topStack) {
          case Lex_BPlus:
          case Lex_BMinus:
          case Lex_OBrace:
            return false;
          default:
            return true;
        }
      case Lex_Power:
        switch(topStack) {
          case Lex_BPlus:
          case Lex_BMinus:
          case Lex_Times:
          case Lex_Div:
          case Lex_UMinus:
          case Lex_OBrace:
            return false;
          default:
            return true;
        }
      case Lex_CBrace:
        return true;

      default:
        return false;
    }

  }

}

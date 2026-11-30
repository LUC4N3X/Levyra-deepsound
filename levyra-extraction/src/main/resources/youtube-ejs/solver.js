/* EJS: Unlicense; Meriyah: ISC; Astring: MIT. See third_party/youtube-ejs/NOTICE.md. */
var LevyraEjs = (() => {
  var Nt = Object.defineProperty;
  var Cn = Object.getOwnPropertyDescriptor;
  var Sn = Object.getOwnPropertyNames;
  var An = Object.prototype.hasOwnProperty;
  var In = (t, e, n) => e in t ? Nt(t, e, { enumerable: !0, configurable: !0, writable: !0, value: n }) : t[e] = n;
  var Ln = (t, e) => {
    for (var n in e)
      Nt(t, n, { get: e[n], enumerable: !0 });
  }, Nn = (t, e, n, i) => {
    if (e && typeof e == "object" || typeof e == "function")
      for (let o of Sn(e))
        !An.call(t, o) && o !== n && Nt(t, o, { get: () => e[o], enumerable: !(i = Cn(e, o)) || i.enumerable });
    return t;
  };
  var Dn = (t) => Nn(Nt({}, "__esModule", { value: !0 }), t);
  var L = (t, e, n) => In(t, typeof e != "symbol" ? e + "" : e, n);

  // entry.ts
  var B1 = {};
  Ln(B1, {
    exportsFor: () => V1
  });

  // node_modules/astring/dist/astring.mjs
  var { stringify: On } = JSON;
  if (!String.prototype.repeat)
    throw new Error(
      "String.prototype.repeat is undefined, see https://github.com/davidbonnet/astring#installation"
    );
  if (!String.prototype.endsWith)
    throw new Error(
      "String.prototype.endsWith is undefined, see https://github.com/davidbonnet/astring#installation"
    );
  var Dt = {
    "||": 2,
    "??": 3,
    "&&": 4,
    "|": 5,
    "^": 6,
    "&": 7,
    "==": 8,
    "!=": 8,
    "===": 8,
    "!==": 8,
    "<": 9,
    ">": 9,
    "<=": 9,
    ">=": 9,
    in: 9,
    instanceof: 9,
    "<<": 10,
    ">>": 10,
    ">>>": 10,
    "+": 11,
    "-": 11,
    "*": 12,
    "%": 12,
    "/": 12,
    "**": 13
  }, W = 17, Pn = {
    // Definitions
    ArrayExpression: 20,
    TaggedTemplateExpression: 20,
    ThisExpression: 20,
    Identifier: 20,
    PrivateIdentifier: 20,
    Literal: 18,
    TemplateLiteral: 20,
    Super: 20,
    SequenceExpression: 20,
    // Operations
    MemberExpression: 19,
    ChainExpression: 19,
    CallExpression: 19,
    NewExpression: 19,
    // Other definitions
    ArrowFunctionExpression: W,
    ClassExpression: W,
    FunctionExpression: W,
    ObjectExpression: W,
    // Other operations
    UpdateExpression: 16,
    UnaryExpression: 15,
    AwaitExpression: 15,
    BinaryExpression: 14,
    LogicalExpression: 13,
    ConditionalExpression: 4,
    AssignmentExpression: 3,
    YieldExpression: 2,
    RestElement: 1
  };
  function dt(t, e) {
    let { generator: n } = t;
    if (t.write("("), e != null && e.length > 0) {
      n[e[0].type](e[0], t);
      let { length: i } = e;
      for (let o = 1; o < i; o++) {
        let l = e[o];
        t.write(", "), n[l.type](l, t);
      }
    }
    t.write(")");
  }
  function Ve(t, e, n, i) {
    let o = t.expressionsPrecedence[e.type];
    if (o === W)
      return !0;
    let l = t.expressionsPrecedence[n.type];
    return o !== l ? !i && o === 15 && l === 14 && n.operator === "**" || o < l : o !== 13 && o !== 14 ? !1 : e.operator === "**" && n.operator === "**" ? !i : o === 13 && l === 13 && (e.operator === "??" || n.operator === "??") ? !0 : i ? Dt[e.operator] <= Dt[n.operator] : Dt[e.operator] < Dt[n.operator];
  }
  function Ot(t, e, n, i) {
    let { generator: o } = t;
    Ve(t, e, n, i) ? (t.write("("), o[e.type](e, t), t.write(")")) : o[e.type](e, t);
  }
  function Vn(t, e, n, i) {
    let o = e.split(`
`), l = o.length - 1;
    if (t.write(o[0].trim()), l > 0) {
      t.write(i);
      for (let u = 1; u < l; u++)
        t.write(n + o[u].trim() + i);
      t.write(n + o[l].trim());
    }
  }
  function q(t, e, n, i) {
    let { length: o } = e;
    for (let l = 0; l < o; l++) {
      let u = e[l];
      t.write(n), u.type[0] === "L" ? t.write("// " + u.value.trim() + `
`, u) : (t.write("/*"), Vn(t, u.value, n, i), t.write("*/" + i));
    }
  }
  function Bn(t) {
    let e = t;
    for (; e != null; ) {
      let { type: n } = e;
      if (n[0] === "C" && n[1] === "a")
        return !0;
      if (n[0] === "M" && n[1] === "e" && n[2] === "m")
        e = e.object;
      else
        return !1;
    }
  }
  function Qt(t, e) {
    let { generator: n } = t, { declarations: i } = e;
    t.write(e.kind + " ");
    let { length: o } = i;
    if (o > 0) {
      n.VariableDeclarator(i[0], t);
      for (let l = 1; l < o; l++)
        t.write(", "), n.VariableDeclarator(i[l], t);
    }
  }
  var Ie, Le, Ne, De, Oe, Pe, Fn = {
    /*
    Default generator.
    */
    Program(t, e) {
      let n = e.indent.repeat(e.indentLevel), { lineEnd: i, writeComments: o } = e;
      o && t.comments != null && q(e, t.comments, n, i);
      let l = t.body, { length: u } = l;
      for (let f = 0; f < u; f++) {
        let c = l[f];
        o && c.comments != null && q(e, c.comments, n, i), e.write(n), this[c.type](c, e), e.write(i);
      }
      o && t.trailingComments != null && q(e, t.trailingComments, n, i);
    },
    BlockStatement: Pe = function(t, e) {
      let n = e.indent.repeat(e.indentLevel++), { lineEnd: i, writeComments: o } = e, l = n + e.indent;
      e.write("{");
      let u = t.body;
      if (u != null && u.length > 0) {
        e.write(i), o && t.comments != null && q(e, t.comments, l, i);
        let { length: f } = u;
        for (let c = 0; c < f; c++) {
          let s = u[c];
          o && s.comments != null && q(e, s.comments, l, i), e.write(l), this[s.type](s, e), e.write(i);
        }
        e.write(n);
      } else
        o && t.comments != null && (e.write(i), q(e, t.comments, l, i), e.write(n));
      o && t.trailingComments != null && q(e, t.trailingComments, l, i), e.write("}"), e.indentLevel--;
    },
    ClassBody: Pe,
    StaticBlock(t, e) {
      e.write("static "), this.BlockStatement(t, e);
    },
    EmptyStatement(t, e) {
      e.write(";");
    },
    ExpressionStatement(t, e) {
      let n = e.expressionsPrecedence[t.expression.type];
      n === W || n === 3 && t.expression.left.type[0] === "O" ? (e.write("("), this[t.expression.type](t.expression, e), e.write(")")) : this[t.expression.type](t.expression, e), e.write(";");
    },
    IfStatement(t, e) {
      e.write("if ("), this[t.test.type](t.test, e), e.write(") "), this[t.consequent.type](t.consequent, e), t.alternate != null && (e.write(" else "), this[t.alternate.type](t.alternate, e));
    },
    LabeledStatement(t, e) {
      this[t.label.type](t.label, e), e.write(": "), this[t.body.type](t.body, e);
    },
    BreakStatement(t, e) {
      e.write("break"), t.label != null && (e.write(" "), this[t.label.type](t.label, e)), e.write(";");
    },
    ContinueStatement(t, e) {
      e.write("continue"), t.label != null && (e.write(" "), this[t.label.type](t.label, e)), e.write(";");
    },
    WithStatement(t, e) {
      e.write("with ("), this[t.object.type](t.object, e), e.write(") "), this[t.body.type](t.body, e);
    },
    SwitchStatement(t, e) {
      let n = e.indent.repeat(e.indentLevel++), { lineEnd: i, writeComments: o } = e;
      e.indentLevel++;
      let l = n + e.indent, u = l + e.indent;
      e.write("switch ("), this[t.discriminant.type](t.discriminant, e), e.write(") {" + i);
      let { cases: f } = t, { length: c } = f;
      for (let s = 0; s < c; s++) {
        let g = f[s];
        o && g.comments != null && q(e, g.comments, l, i), g.test ? (e.write(l + "case "), this[g.test.type](g.test, e), e.write(":" + i)) : e.write(l + "default:" + i);
        let { consequent: d } = g, { length: h } = d;
        for (let y = 0; y < h; y++) {
          let w = d[y];
          o && w.comments != null && q(e, w.comments, u, i), e.write(u), this[w.type](w, e), e.write(i);
        }
      }
      e.indentLevel -= 2, e.write(n + "}");
    },
    ReturnStatement(t, e) {
      e.write("return"), t.argument && (e.write(" "), this[t.argument.type](t.argument, e)), e.write(";");
    },
    ThrowStatement(t, e) {
      e.write("throw "), this[t.argument.type](t.argument, e), e.write(";");
    },
    TryStatement(t, e) {
      if (e.write("try "), this[t.block.type](t.block, e), t.handler) {
        let { handler: n } = t;
        n.param == null ? e.write(" catch ") : (e.write(" catch ("), this[n.param.type](n.param, e), e.write(") ")), this[n.body.type](n.body, e);
      }
      t.finalizer && (e.write(" finally "), this[t.finalizer.type](t.finalizer, e));
    },
    WhileStatement(t, e) {
      e.write("while ("), this[t.test.type](t.test, e), e.write(") "), this[t.body.type](t.body, e);
    },
    DoWhileStatement(t, e) {
      e.write("do "), this[t.body.type](t.body, e), e.write(" while ("), this[t.test.type](t.test, e), e.write(");");
    },
    ForStatement(t, e) {
      if (e.write("for ("), t.init != null) {
        let { init: n } = t;
        n.type[0] === "V" ? Qt(e, n) : this[n.type](n, e);
      }
      e.write("; "), t.test && this[t.test.type](t.test, e), e.write("; "), t.update && this[t.update.type](t.update, e), e.write(") "), this[t.body.type](t.body, e);
    },
    ForInStatement: Ie = function(t, e) {
      e.write(`for ${t.await ? "await " : ""}(`);
      let { left: n } = t;
      n.type[0] === "V" ? Qt(e, n) : this[n.type](n, e), e.write(t.type[3] === "I" ? " in " : " of "), this[t.right.type](t.right, e), e.write(") "), this[t.body.type](t.body, e);
    },
    ForOfStatement: Ie,
    DebuggerStatement(t, e) {
      e.write("debugger;", t);
    },
    FunctionDeclaration: Le = function(t, e) {
      e.write(
        (t.async ? "async " : "") + (t.generator ? "function* " : "function ") + (t.id ? t.id.name : ""),
        t
      ), dt(e, t.params), e.write(" "), this[t.body.type](t.body, e);
    },
    FunctionExpression: Le,
    VariableDeclaration(t, e) {
      Qt(e, t), e.write(";");
    },
    VariableDeclarator(t, e) {
      this[t.id.type](t.id, e), t.init != null && (e.write(" = "), this[t.init.type](t.init, e));
    },
    ClassDeclaration(t, e) {
      if (e.write("class " + (t.id ? `${t.id.name} ` : ""), t), t.superClass) {
        e.write("extends ");
        let { superClass: n } = t, { type: i } = n, o = e.expressionsPrecedence[i];
        (i[0] !== "C" || i[1] !== "l" || i[5] !== "E") && (o === W || o < e.expressionsPrecedence.ClassExpression) ? (e.write("("), this[t.superClass.type](n, e), e.write(")")) : this[n.type](n, e), e.write(" ");
      }
      this.ClassBody(t.body, e);
    },
    ImportDeclaration(t, e) {
      e.write("import ");
      let { specifiers: n, attributes: i } = t, { length: o } = n, l = 0;
      if (o > 0) {
        for (; l < o; ) {
          l > 0 && e.write(", ");
          let u = n[l], f = u.type[6];
          if (f === "D")
            e.write(u.local.name, u), l++;
          else if (f === "N")
            e.write("* as " + u.local.name, u), l++;
          else
            break;
        }
        if (l < o) {
          for (e.write("{"); ; ) {
            let u = n[l], { name: f } = u.imported;
            if (e.write(f, u), f !== u.local.name && e.write(" as " + u.local.name), ++l < o)
              e.write(", ");
            else
              break;
          }
          e.write("}");
        }
        e.write(" from ");
      }
      if (this.Literal(t.source, e), i && i.length > 0) {
        e.write(" with { ");
        for (let u = 0; u < i.length; u++)
          this.ImportAttribute(i[u], e), u < i.length - 1 && e.write(", ");
        e.write(" }");
      }
      e.write(";");
    },
    ImportAttribute(t, e) {
      this.Identifier(t.key, e), e.write(": "), this.Literal(t.value, e);
    },
    ImportExpression(t, e) {
      e.write("import("), this[t.source.type](t.source, e), e.write(")");
    },
    ExportDefaultDeclaration(t, e) {
      e.write("export default "), this[t.declaration.type](t.declaration, e), e.expressionsPrecedence[t.declaration.type] != null && t.declaration.type[0] !== "F" && e.write(";");
    },
    ExportNamedDeclaration(t, e) {
      if (e.write("export "), t.declaration)
        this[t.declaration.type](t.declaration, e);
      else {
        e.write("{");
        let { specifiers: n } = t, { length: i } = n;
        if (i > 0)
          for (let o = 0; ; ) {
            let l = n[o], { name: u } = l.local;
            if (e.write(u, l), u !== l.exported.name && e.write(" as " + l.exported.name), ++o < i)
              e.write(", ");
            else
              break;
          }
        if (e.write("}"), t.source && (e.write(" from "), this.Literal(t.source, e)), t.attributes && t.attributes.length > 0) {
          e.write(" with { ");
          for (let o = 0; o < t.attributes.length; o++)
            this.ImportAttribute(t.attributes[o], e), o < t.attributes.length - 1 && e.write(", ");
          e.write(" }");
        }
        e.write(";");
      }
    },
    ExportAllDeclaration(t, e) {
      if (t.exported != null ? e.write("export * as " + t.exported.name + " from ") : e.write("export * from "), this.Literal(t.source, e), t.attributes && t.attributes.length > 0) {
        e.write(" with { ");
        for (let n = 0; n < t.attributes.length; n++)
          this.ImportAttribute(t.attributes[n], e), n < t.attributes.length - 1 && e.write(", ");
        e.write(" }");
      }
      e.write(";");
    },
    MethodDefinition(t, e) {
      t.static && e.write("static ");
      let n = t.kind[0];
      (n === "g" || n === "s") && e.write(t.kind + " "), t.value.async && e.write("async "), t.value.generator && e.write("*"), t.computed ? (e.write("["), this[t.key.type](t.key, e), e.write("]")) : this[t.key.type](t.key, e), dt(e, t.value.params), e.write(" "), this[t.value.body.type](t.value.body, e);
    },
    ClassExpression(t, e) {
      this.ClassDeclaration(t, e);
    },
    ArrowFunctionExpression(t, e) {
      e.write(t.async ? "async " : "", t);
      let { params: n } = t;
      n != null && (n.length === 1 && n[0].type[0] === "I" ? e.write(n[0].name, n[0]) : dt(e, t.params)), e.write(" => "), t.body.type[0] === "O" ? (e.write("("), this.ObjectExpression(t.body, e), e.write(")")) : this[t.body.type](t.body, e);
    },
    ThisExpression(t, e) {
      e.write("this", t);
    },
    Super(t, e) {
      e.write("super", t);
    },
    RestElement: Ne = function(t, e) {
      e.write("..."), this[t.argument.type](t.argument, e);
    },
    SpreadElement: Ne,
    YieldExpression(t, e) {
      e.write(t.delegate ? "yield*" : "yield"), t.argument && (e.write(" "), this[t.argument.type](t.argument, e));
    },
    AwaitExpression(t, e) {
      e.write("await ", t), Ot(e, t.argument, t);
    },
    TemplateLiteral(t, e) {
      let { quasis: n, expressions: i } = t;
      e.write("`");
      let { length: o } = i;
      for (let u = 0; u < o; u++) {
        let f = i[u], c = n[u];
        e.write(c.value.raw, c), e.write("${"), this[f.type](f, e), e.write("}");
      }
      let l = n[n.length - 1];
      e.write(l.value.raw, l), e.write("`");
    },
    TemplateElement(t, e) {
      e.write(t.value.raw, t);
    },
    TaggedTemplateExpression(t, e) {
      Ot(e, t.tag, t), this[t.quasi.type](t.quasi, e);
    },
    ArrayExpression: Oe = function(t, e) {
      if (e.write("["), t.elements.length > 0) {
        let { elements: n } = t, { length: i } = n;
        for (let o = 0; ; ) {
          let l = n[o];
          if (l != null && this[l.type](l, e), ++o < i)
            e.write(", ");
          else {
            l == null && e.write(", ");
            break;
          }
        }
      }
      e.write("]");
    },
    ArrayPattern: Oe,
    ObjectExpression(t, e) {
      let n = e.indent.repeat(e.indentLevel++), { lineEnd: i, writeComments: o } = e, l = n + e.indent;
      if (e.write("{"), t.properties.length > 0) {
        e.write(i), o && t.comments != null && q(e, t.comments, l, i);
        let u = "," + i, { properties: f } = t, { length: c } = f;
        for (let s = 0; ; ) {
          let g = f[s];
          if (o && g.comments != null && q(e, g.comments, l, i), e.write(l), this[g.type](g, e), ++s < c)
            e.write(u);
          else
            break;
        }
        e.write(i), o && t.trailingComments != null && q(e, t.trailingComments, l, i), e.write(n + "}");
      } else o ? t.comments != null ? (e.write(i), q(e, t.comments, l, i), t.trailingComments != null && q(e, t.trailingComments, l, i), e.write(n + "}")) : t.trailingComments != null ? (e.write(i), q(e, t.trailingComments, l, i), e.write(n + "}")) : e.write("}") : e.write("}");
      e.indentLevel--;
    },
    Property(t, e) {
      t.method || t.kind[0] !== "i" ? this.MethodDefinition(t, e) : (t.shorthand || (t.computed ? (e.write("["), this[t.key.type](t.key, e), e.write("]")) : this[t.key.type](t.key, e), e.write(": ")), this[t.value.type](t.value, e));
    },
    PropertyDefinition(t, e) {
      if (t.static && e.write("static "), t.computed && e.write("["), this[t.key.type](t.key, e), t.computed && e.write("]"), t.value == null) {
        t.key.type[0] !== "F" && e.write(";");
        return;
      }
      e.write(" = "), this[t.value.type](t.value, e), e.write(";");
    },
    ObjectPattern(t, e) {
      if (e.write("{"), t.properties.length > 0) {
        let { properties: n } = t, { length: i } = n;
        for (let o = 0; this[n[o].type](n[o], e), ++o < i; )
          e.write(", ");
      }
      e.write("}");
    },
    SequenceExpression(t, e) {
      dt(e, t.expressions);
    },
    UnaryExpression(t, e) {
      if (t.prefix) {
        let {
          operator: n,
          argument: i,
          argument: { type: o }
        } = t;
        e.write(n);
        let l = Ve(e, i, t);
        !l && (n.length > 1 || o[0] === "U" && (o[1] === "n" || o[1] === "p") && i.prefix && i.operator[0] === n && (n === "+" || n === "-")) && e.write(" "), l ? (e.write(n.length > 1 ? " (" : "("), this[o](i, e), e.write(")")) : this[o](i, e);
      } else
        this[t.argument.type](t.argument, e), e.write(t.operator);
    },
    UpdateExpression(t, e) {
      t.prefix ? (e.write(t.operator), this[t.argument.type](t.argument, e)) : (this[t.argument.type](t.argument, e), e.write(t.operator));
    },
    AssignmentExpression(t, e) {
      this[t.left.type](t.left, e), e.write(" " + t.operator + " "), this[t.right.type](t.right, e);
    },
    AssignmentPattern(t, e) {
      this[t.left.type](t.left, e), e.write(" = "), this[t.right.type](t.right, e);
    },
    BinaryExpression: De = function(t, e) {
      let n = t.operator === "in";
      n && e.write("("), Ot(e, t.left, t, !1), e.write(" " + t.operator + " "), Ot(e, t.right, t, !0), n && e.write(")");
    },
    LogicalExpression: De,
    ConditionalExpression(t, e) {
      let { test: n } = t, i = e.expressionsPrecedence[n.type];
      i === W || i <= e.expressionsPrecedence.ConditionalExpression ? (e.write("("), this[n.type](n, e), e.write(")")) : this[n.type](n, e), e.write(" ? "), this[t.consequent.type](t.consequent, e), e.write(" : "), this[t.alternate.type](t.alternate, e);
    },
    NewExpression(t, e) {
      e.write("new ");
      let n = e.expressionsPrecedence[t.callee.type];
      n === W || n < e.expressionsPrecedence.CallExpression || Bn(t.callee) ? (e.write("("), this[t.callee.type](t.callee, e), e.write(")")) : this[t.callee.type](t.callee, e), dt(e, t.arguments);
    },
    CallExpression(t, e) {
      let n = e.expressionsPrecedence[t.callee.type];
      n === W || n < e.expressionsPrecedence.CallExpression ? (e.write("("), this[t.callee.type](t.callee, e), e.write(")")) : this[t.callee.type](t.callee, e), t.optional && e.write("?."), dt(e, t.arguments);
    },
    ChainExpression(t, e) {
      this[t.expression.type](t.expression, e);
    },
    MemberExpression(t, e) {
      let n = e.expressionsPrecedence[t.object.type];
      n === W || n < e.expressionsPrecedence.MemberExpression ? (e.write("("), this[t.object.type](t.object, e), e.write(")")) : this[t.object.type](t.object, e), t.computed ? (t.optional && e.write("?."), e.write("["), this[t.property.type](t.property, e), e.write("]")) : (t.optional ? e.write("?.") : e.write("."), this[t.property.type](t.property, e));
    },
    MetaProperty(t, e) {
      e.write(t.meta.name + "." + t.property.name, t);
    },
    Identifier(t, e) {
      e.write(t.name, t);
    },
    PrivateIdentifier(t, e) {
      e.write(`#${t.name}`, t);
    },
    Literal(t, e) {
      t.raw != null ? e.write(t.raw, t) : t.regex != null ? this.RegExpLiteral(t, e) : t.bigint != null ? e.write(t.bigint + "n", t) : e.write(On(t.value), t);
    },
    RegExpLiteral(t, e) {
      let { regex: n } = t;
      e.write(`/${n.pattern}/${n.flags}`, t);
    }
  }, Mn = {};
  var Gt = class {
    constructor(e) {
      let n = e ?? Mn;
      this.output = "", n.output != null ? (this.output = n.output, this.write = this.writeToStream) : this.output = "", this.generator = n.generator != null ? n.generator : Fn, this.expressionsPrecedence = n.expressionsPrecedence != null ? n.expressionsPrecedence : Pn, this.indent = n.indent != null ? n.indent : "  ", this.lineEnd = n.lineEnd != null ? n.lineEnd : `
`, this.indentLevel = n.startingIndentLevel != null ? n.startingIndentLevel : 0, this.writeComments = n.comments ? n.comments : !1, n.sourceMap != null && (this.write = n.output == null ? this.writeAndMap : this.writeToStreamAndMap, this.sourceMap = n.sourceMap, this.line = 1, this.column = 0, this.lineEndSize = this.lineEnd.split(`
`).length - 1, this.mapping = {
        original: null,
        // Uses the entire state to avoid generating ephemeral objects
        generated: this,
        name: void 0,
        source: n.sourceMap.file || n.sourceMap._file
      });
    }
    write(e) {
      this.output += e;
    }
    writeToStream(e) {
      this.output.write(e);
    }
    writeAndMap(e, n) {
      this.output += e, this.map(e, n);
    }
    writeToStreamAndMap(e, n) {
      this.output.write(e), this.map(e, n);
    }
    map(e, n) {
      if (n != null) {
        let { type: l } = n;
        if (l[0] === "L" && l[2] === "n") {
          this.column = 0, this.line++;
          return;
        }
        if (n.loc != null) {
          let { mapping: u } = this;
          u.original = n.loc.start, u.name = n.name, this.sourceMap.addMapping(u);
        }
        if (l[0] === "T" && l[8] === "E" || l[0] === "L" && l[1] === "i" && typeof n.value == "string") {
          let { length: u } = e, { column: f, line: c } = this;
          for (let s = 0; s < u; s++)
            e[s] === `
` ? (f = 0, c++) : f++;
          this.column = f, this.line = c;
          return;
        }
      }
      let { length: i } = e, { lineEnd: o } = this;
      i > 0 && (this.lineEndSize > 0 && (o.length === 1 ? e[i - 1] === o : e.endsWith(o)) ? (this.line += this.lineEndSize, this.column = 0) : this.column += i);
    }
    toString() {
      return this.output;
    }
  };
  function H(t, e) {
    let n = new Gt(e);
    return n.generator[t.type](t, n), n.output;
  }

  // node_modules/meriyah/dist/meriyah.mjs
  var Rn = "7.4.2", jn = {
    version: Rn
  }, Ue = ((t, e) => {
    let n = new Uint32Array(69632), i = 0, o = 0;
    for (; i < 2661; ) {
      let l = t[i++];
      if (l < 0)
        o -= l;
      else {
        let u = t[i++];
        l & 2 && (u = e[u]), l & 1 ? n.fill(u, o, o += t[i++]) : n[o++] = u;
      }
    }
    return n;
  })([-1, 2, 23, 2, 24, 2, 5, -1, 0, 77595648, 3, 42, 2, 3, 0, 14, 2, 60, 2, 61, 3, 0, 3, 0, 3168796671, 0, 4294956992, 2, 1, 2, 0, 2, 39, 3, 0, 4, 0, 4294966523, 3, 0, 4, 2, 15, 2, 62, 2, 0, 0, 4294842879, 0, 3221225471, 0, 4294902710, 2, 63, 0, 134152192, 3, 0, 2, 0, 4294951935, 3, 0, 2, 0, 2683305983, 0, 2684354047, 2, 16, 2, 0, 0, 4294961151, 3, 0, 2, 2, 17, 2, 0, 0, 608174079, 2, 0, 2, 56, 2, 7, 2, 6, 0, 4286643967, 3, 0, 2, 2, 1, 3, 0, 3, 0, 4294901711, 2, 38, 0, 4089839103, 0, 2961209759, 0, 1342439375, 0, 4294543342, 0, 3547201023, 0, 1577204103, 0, 4194240, 0, 4294688750, 2, 2, 0, 80831, 0, 4261478351, 0, 4294549486, 2, 2, 0, 2969057695, 0, 196559, 0, 3594373100, 0, 3288319768, 0, 8469959, 0, 65472, 2, 3, 0, 4093640191, 0, 929054175, 0, 65487, 0, 4294828015, 0, 4092591615, 0, 1885355487, 0, 982991, 2, 3, 2, 0, 0, 2163244511, 0, 4227923919, 0, 4236247022, 2, 68, 0, 4284449919, 0, 851904, 2, 4, 2, 12, 0, 67076095, -1, 2, 69, 0, 1073741743, 0, 4093607775, -1, 0, 50331649, 0, 3265266687, 2, 32, 0, 4294844415, 0, 4278190047, 2, 18, 2, 139, -1, 3, 0, 2, 2, 28, 2, 0, 2, 10, 2, 0, 2, 14, 2, 20, 3, 0, 10, 2, 71, 2, 0, 2, 72, 2, 73, 2, 74, 2, 0, 2, 75, 2, 0, 2, 11, 0, 261632, 2, 22, 3, 0, 2, 2, 13, 2, 4, 3, 0, 18, 2, 76, 2, 5, 3, 0, 2, 2, 77, 0, 2151677951, 2, 26, 2, 9, 0, 909311, 3, 0, 2, 0, 814743551, 2, 64, 0, 67090432, 3, 0, 2, 2, 40, 2, 0, 2, 6, 2, 0, 2, 29, 2, 8, 0, 268374015, 2, 109, 2, 48, 2, 0, 2, 78, 0, 134153215, -1, 2, 7, 2, 0, 2, 8, 0, 2684354559, 0, 67044351, 0, 3221160064, 2, 0, 2, 27, 3, 0, 2, 2, 50, 0, 1046528, 3, 0, 3, 2, 9, 2, 0, 2, 127, 0, 4294960127, 2, 10, 2, 6, 2, 11, 0, 4294377472, 2, 12, 3, 0, 16, 2, 13, 2, 0, 2, 80, 2, 10, 2, 0, 2, 81, 2, 82, 2, 83, 0, 12288, 2, 51, 0, 1048577, 2, 84, 2, 85, -1, 0, 536805376, 0, 131042, 2, 86, 2, 87, 2, 88, 2, 0, 2, 33, -83, 3, 0, 7, 0, 1046559, 2, 0, 2, 14, 2, 0, 0, 2147516671, 2, 19, 3, 89, 2, 2, 0, -16, 2, 90, 0, 524222462, 2, 4, 2, 0, 0, 4269801471, 2, 4, 3, 0, 2, 2, 25, 2, 15, 3, 0, 2, 2, 57, 2, 0, -1, 2, 16, -16, 3, 0, 206, -2, 3, 0, 692, 2, 70, -1, 2, 16, 2, 10, 3, 0, 8, 2, 92, 2, 133, 2, 0, 0, 3220242431, 3, 0, 3, 2, 17, 2, 93, 2, 94, 3, 0, 2, 2, 95, 2, 0, 2, 10, 2, 96, 2, 0, 0, 4351, 2, 0, 2, 9, 3, 0, 2, 0, 67043391, 0, 3909091327, 2, 0, 2, 21, 2, 9, 2, 18, 3, 0, 2, 0, 67076097, 2, 8, 2, 0, 2, 19, 0, 67059711, 0, 4236247039, 3, 0, 2, 0, 939524103, 0, 8191999, 2, 100, 2, 101, 2, 20, 2, 102, 3, 0, 3, 0, 67057663, 3, 0, 349, 2, 47, 2, 103, 2, 7, -264, 3, 0, 11, 2, 21, 3, 0, 2, 2, 31, -1, 0, 3774349439, 2, 104, 2, 105, 3, 0, 2, 2, 17, 2, 106, 3, 0, 10, 2, 10, 2, 16, 2, 0, 2, 44, 2, 0, 2, 30, 2, 107, 2, 22, 0, 1638399, 0, 57344, 2, 108, 3, 0, 3, 2, 18, 2, 23, 2, 24, 2, 5, 2, 25, 2, 0, 2, 8, 2, 110, -1, 2, 111, 2, 112, 2, 113, -1, 3, 0, 3, 2, 12, -2, 2, 0, 2, 26, -3, 0, 536870912, -4, 2, 18, 2, 0, 2, 27, 0, 1, 2, 0, 2, 55, 2, 6, 2, 12, 2, 10, 2, 0, 2, 114, -1, 3, 0, 4, 2, 10, 2, 28, 2, 115, 2, 7, 2, 0, 2, 116, 2, 0, 2, 117, 2, 118, 2, 119, 2, 0, 2, 9, 3, 0, 9, 2, 19, 2, 29, 2, 30, 2, 120, 2, 46, -2, 2, 121, 2, 122, 2, 29, 2, 19, 2, 8, -2, 2, 123, 2, 29, 3, 31, 2, -1, 2, 0, 2, 37, -2, 0, 4277137519, 0, 2269118463, -1, 3, 18, 2, -1, 2, 32, 2, 36, 2, 0, 3, 29, 2, 2, 34, 2, 17, -3, 3, 0, 2, 2, 33, -1, 2, 0, 2, 34, 2, 0, 2, 34, 2, 0, 2, 45, 2, 0, 0, 4294950463, 2, 35, -7, 2, 0, 0, 203775, 0, 4261476604, 2, 53, 2, 18, 2, 41, 2, 27, 2, 16, 2, 35, 2, 16, 2, 124, 2, 19, 3, 0, 2, 2, 36, 0, 2151677888, 2, 0, 2, 12, 0, 4294901764, 2, 149, 2, 0, 2, 52, 0, 4294902e3, 0, 5242879, 3, 0, 2, 0, 402644511, -1, 2, 128, 2, 37, 0, 3, -1, 2, 129, 2, 130, 2, 0, 0, 67045375, 2, 38, 0, 4226678271, 0, 3766565279, 0, 2039759, 2, 132, 2, 39, 0, 1046437, 0, 6, 3, 0, 2, 0, 3288270847, 0, 3, 3, 0, 2, 0, 67043519, -5, 2, 0, 0, 4282384383, 0, 1056964609, -1, 3, 0, 2, 0, 67043345, -1, 2, 0, 2, 40, 2, 28, 2, 79, 2, 11, 2, 58, 2, 36, -5, 2, 0, 2, 12, -3, 3, 0, 2, 0, 2147484671, 2, 134, 0, 4190109695, 2, 49, -2, 2, 135, 0, 4244635647, 0, 27, 2, 0, 2, 8, 2, 41, 2, 0, 2, 65, 2, 16, 2, 0, 2, 40, 2, 136, -2, 2, 30, -2, 2, 0, 2, 43, 2, 54, 2, 42, 2, 43, 2, 137, 2, 44, 0, 8388351, -2, 2, 138, 0, 3028287487, 2, 45, 2, 140, 0, 33259519, 2, 28, 2, 7, 2, 125, -7, 2, 19, 2, 46, 0, 3355443199, 0, 134152199, -2, 2, 66, -2, 3, 0, 28, 2, 31, -3, 3, 0, 3, 2, 141, 3, 0, 6, 2, 47, 3, 0, 9, 2, 36, -71, 2, 16, 3, 0, 2, 2, 27, 3, 0, 33, 2, 22, 2, 29, 3, 0, 124, 2, 12, 3, 0, 18, 2, 36, -213, 2, 0, 2, 31, -54, 3, 0, 17, 2, 40, 2, 8, 2, 28, 2, 0, 2, 8, 2, 28, 2, 48, 2, 0, 2, 19, 2, 49, 2, 142, 2, 22, -13, 2, 0, 2, 50, -6, 3, 0, 2, -1, 2, 143, 2, 9, -1, 3, 0, 2, 0, 4294936575, 2, 0, 0, 4294934783, -2, 0, 8323099, 3, 0, 230, 2, 12, 2, 51, 2, 0, 0, 1, -2, 3, 0, 3, 2, 34, 3, 0, 28, 2, 17, 2, 0, 2, 34, -240, 2, 144, 3, 0, 9, 2, 145, 2, 146, 2, 147, 3, 0, 11, 2, 7, -72, 3, 0, 3, 2, 148, 0, 1677656575, -130, 2, 23, -16, 2, 0, 2, 21, 2, 36, -14, 0, 384, -1, 0, 4161266656, 0, 4071, 0, 15360, -4, 0, 2550595612, -1, 0, 3, -11, 3, 0, 2, 2, 52, 2, 0, 2, 150, 2, 151, 2, 59, 2, 0, 2, 152, 2, 153, 2, 154, 3, 0, 10, 2, 155, 2, 156, 2, 20, 3, 52, 2, 3, 53, 2, 3, 54, 2, 0, 4294954999, 2, 0, -16, 2, 0, 2, 91, 2, 0, 0, 2105343, 0, 4160749584, 0, 65534, -34, 3, 0, 4, 2, 158, -1, 2, 55, 2, 0, 0, 4194303871, 0, 4294903771, 2, 0, 2, 56, 2, 99, -3, 2, 0, 0, 1073684479, 0, 17407, -9, 2, 16, 2, 57, 2, 0, 2, 31, -14, 2, 16, 2, 31, -6, 2, 16, 2, 12, -6, 2, 8, 0, 3225419775, -7, 2, 159, 3, 0, 6, 0, 8323103, -1, 3, 0, 2, 2, 58, -37, 2, 59, 2, 160, 2, 161, 2, 162, 2, 163, 2, 164, -105, 2, 23, -32, 3, 0, 1335, -1, 3, 0, 136, 2, 8, 3, 0, 180, 2, 21, 3, 0, 233, 2, 165, 3, 0, 18, 2, 10, -77, 3, 0, 16, 2, 10, -47, 3, 0, 154, 2, 6, 3, 0, 264, 2, 31, -1244, 3, 0, 354, -20518, 3, 0, 7, 2, 22, -6130, 3, 5, 2, -1, 0, 69207040, 3, 42, 2, 3, 0, 14, 2, 60, 2, 61, -3, 0, 3168731136, 0, 4294956864, 2, 1, 2, 0, 2, 39, 3, 0, 4, 0, 4294966275, 3, 0, 4, 2, 15, 2, 62, 2, 0, 0, 6655, -1, 2, 16, 2, 63, -1, 2, 0, 0, 2047, 0, 4294885376, 3, 0, 2, 0, 3145727, 0, 2617294944, 0, 4294770688, 2, 22, 2, 55, 3, 0, 2, 0, 131135, 2, 97, 0, 70256639, 0, 71303167, 0, 272, 2, 40, 2, 6, 0, 65279, 2, 0, 2, 64, -1, 2, 98, 2, 65, 0, 4278255616, 0, 4294836227, 0, 4294549473, 0, 600178175, 0, 2952806400, 0, 268632067, 0, 4294543328, 0, 57540095, 0, 1577058304, 0, 1835008, 0, 4294688736, 2, 67, 2, 66, 0, 33554435, 2, 131, 2, 67, 0, 2952790016, 0, 131075, 0, 3594373096, 0, 67094296, 2, 66, -1, 0, 4294828e3, 0, 603979263, 0, 922746880, 0, 3, 0, 4294828001, 0, 602930687, 0, 1879048192, 0, 393219, 0, 4294828016, 0, 671088639, 0, 2154840064, 0, 4227858435, 0, 4236247008, 2, 68, 2, 36, -1, 2, 4, 0, 917503, 2, 36, -1, 2, 69, 0, 537788335, 0, 4026531935, -1, 0, 1, -1, 2, 32, 2, 70, 0, 7936, -3, 2, 0, 0, 2147485695, 0, 1010761728, 0, 4292984930, 0, 16387, 2, 0, 2, 14, 2, 20, 3, 0, 10, 2, 71, 2, 0, 2, 72, 2, 73, 2, 74, 2, 0, 2, 75, 2, 0, 2, 12, -1, 2, 22, 3, 0, 2, 2, 13, 2, 4, 3, 0, 18, 2, 76, 2, 5, 3, 0, 2, 2, 77, 0, 2147745791, 3, 17, 2, 0, 122879, 2, 0, 2, 9, 0, 276824064, -2, 3, 0, 2, 2, 40, 2, 0, 0, 4294903295, 2, 0, 2, 29, 2, 8, -1, 2, 16, 2, 48, 2, 0, 2, 78, 2, 64, -1, 2, 19, 2, 0, 2, 26, -2, 0, 128, -2, 2, 25, 2, 9, 0, 8160, -1, 2, 126, 0, 4227907585, 2, 0, 2, 35, 2, 0, 2, 79, 0, 4227915776, 2, 10, 2, 6, 2, 11, -1, 0, 74440192, 3, 0, 6, -2, 3, 0, 8, 2, 13, 2, 0, 2, 80, 2, 10, 2, 0, 2, 81, 2, 82, 2, 83, -3, 2, 84, 2, 85, -3, 2, 86, 2, 87, 2, 88, 2, 0, 2, 33, -83, 3, 0, 7, 0, 817183, 2, 0, 2, 14, 2, 0, 0, 33023, 2, 19, 3, 89, 2, -17, 2, 90, 0, 524157950, 2, 4, 2, 0, 2, 91, 2, 4, 2, 0, 2, 20, 2, 25, 2, 15, 3, 0, 2, 2, 57, 2, 0, -1, 2, 16, -16, 3, 0, 206, -2, 3, 0, 692, 2, 70, -1, 2, 16, 2, 10, 3, 0, 8, 2, 92, 0, 3072, 2, 0, 0, 2147516415, 2, 10, 3, 0, 2, 2, 22, 2, 93, 2, 94, 3, 0, 2, 2, 95, 2, 0, 2, 10, 2, 96, 0, 4294965179, 0, 7, 2, 0, 2, 9, 2, 94, 2, 9, -1, 0, 1761345536, 2, 97, 0, 4294901823, 2, 36, 2, 18, 2, 98, 2, 34, 2, 99, 0, 2080440287, 2, 0, 2, 33, 2, 157, 0, 3296722943, 2, 0, 0, 1046675455, 0, 939524101, 0, 1837055, 2, 100, 2, 101, 2, 20, 2, 102, 3, 0, 3, 0, 7, 3, 0, 349, 2, 47, 2, 103, 2, 7, -264, 3, 0, 11, 2, 21, 3, 0, 2, 2, 31, -1, 0, 2700607615, 2, 104, 2, 105, 3, 0, 2, 2, 17, 2, 106, 3, 0, 10, 2, 10, 2, 16, 2, 0, 2, 44, 2, 0, 2, 30, 2, 107, -3, 2, 108, 3, 0, 3, 2, 18, -1, 3, 5, 2, 2, 109, 2, 0, 2, 8, 2, 110, -1, 2, 111, 2, 112, 2, 113, -1, 3, 0, 3, 2, 12, -2, 2, 0, 2, 26, -8, 2, 18, 2, 0, 2, 27, -1, 2, 0, 2, 55, 2, 6, 2, 29, 2, 10, 2, 0, 2, 114, -1, 3, 0, 4, 2, 10, 2, 16, 2, 115, 2, 7, 2, 0, 2, 116, 2, 0, 2, 117, 2, 118, 2, 119, 2, 0, 2, 9, 3, 0, 9, 2, 19, 2, 29, 2, 30, 2, 120, 2, 46, -2, 2, 121, 2, 122, 2, 29, 2, 19, 2, 8, -2, 2, 123, 2, 29, 3, 31, 2, -1, 2, 0, 2, 37, -2, 0, 4277075969, 2, 29, -1, 3, 18, 2, -1, 2, 32, 2, 124, 2, 0, 3, 29, 2, 2, 34, 2, 17, -3, 3, 0, 2, 2, 33, -1, 2, 0, 2, 34, 2, 0, 2, 34, 2, 0, 2, 79, 2, 97, 0, 4294934591, 2, 35, -7, 2, 0, 2, 125, 0, 4261413116, 2, 57, 2, 18, 2, 41, 2, 35, 2, 16, 0, 3, 2, 16, 2, 124, 2, 19, 2, 126, 2, 127, -1, 0, 2490368, 2, 126, 2, 22, 2, 16, 2, 33, 2, 126, 2, 36, 0, 4294901904, 0, 4718591, 2, 126, 2, 34, 0, 335544350, -1, 2, 128, 0, 2147487743, 0, 1, -1, 2, 129, 2, 130, 2, 8, -1, 2, 131, 2, 67, 0, 3758161920, 0, 3, 2, 132, 0, 12582911, 0, 655360, -1, 2, 0, 2, 26, 0, 2147485568, 0, 3, 2, 0, 2, 22, 0, 176, -5, 2, 0, 2, 57, 0, 251658240, -1, 2, 0, 2, 22, 0, 16, -1, 2, 0, 0, 16779263, -2, 2, 12, -1, 2, 36, -5, 2, 0, 2, 133, -3, 3, 0, 2, 2, 51, 2, 134, 0, 2147549183, 0, 2, -2, 2, 135, 2, 27, 0, 10, 0, 4294965249, 0, 67633151, 0, 4026597376, 2, 0, 0, 536871935, 2, 16, 2, 0, 2, 40, 2, 136, -5, 2, 0, 0, 1, 2, 54, 2, 57, 0, 1, 2, 137, 2, 22, -3, 2, 138, 2, 27, 2, 139, 2, 140, 0, 16778239, 2, 16, 2, 7, 0, 131072, -7, 2, 34, 0, 4294836212, 2, 9, -3, 2, 66, -2, 3, 0, 28, 2, 31, -3, 3, 0, 3, 2, 141, 3, 0, 6, 2, 47, 3, 0, 9, 2, 36, -71, 2, 16, 3, 0, 2, 2, 27, 3, 0, 33, 2, 22, 0, 126, 3, 0, 124, 2, 12, 3, 0, 18, 2, 36, -213, 2, 10, -55, 3, 0, 17, 2, 40, 2, 8, 2, 16, 2, 0, 2, 8, 2, 16, 2, 56, 2, 0, 2, 22, 2, 79, 2, 142, 2, 22, -13, 2, 0, 2, 70, -6, 3, 0, 2, -1, 2, 143, 2, 9, -1, 3, 0, 2, 0, 67583, -1, 2, 106, -2, 0, 8126475, 3, 0, 230, 2, 12, 2, 51, 2, 0, 0, 1, -2, 3, 0, 3, 2, 34, 3, 0, 28, 2, 17, 2, 0, 2, 34, -240, 2, 144, 3, 0, 9, 2, 145, 2, 146, 2, 147, 3, 0, 11, 2, 7, -72, 3, 0, 3, 2, 148, 2, 149, -187, 3, 0, 2, 2, 52, 2, 0, 2, 150, 2, 151, 2, 59, 2, 0, 2, 152, 2, 153, 2, 154, 3, 0, 10, 2, 155, 2, 156, 2, 20, 3, 52, 2, 3, 53, 2, 3, 54, 2, 2, 157, -57, 3, 0, 4, 2, 158, -1, 2, 55, 2, 0, -1, 2, 16, 2, 0, 2, 56, -4, 2, 0, 0, 1065361407, 0, 16384, -9, 2, 16, 2, 56, 2, 0, 2, 133, -14, 2, 16, 2, 133, -6, 2, 16, 0, 81919, -6, 2, 8, 0, 3223273399, -7, 2, 159, 3, 0, 6, 2, 124, -1, 3, 0, 2, 0, 2063, -37, 2, 59, 2, 160, 2, 161, 2, 162, 2, 163, 2, 164, -138, 3, 0, 1335, -1, 3, 0, 136, 2, 8, 3, 0, 180, 2, 21, 3, 0, 233, 2, 165, 3, 0, 18, 2, 10, -77, 3, 0, 16, 2, 10, -47, 3, 0, 154, 2, 6, 3, 0, 264, 2, 31, -1244, 3, 0, 354, -26654], [4294967295, 4294967291, 4092460543, 4294828031, 4294967294, 134217726, 4294903807, 268435455, 2147483647, 1048575, 1073741823, 3892314111, 134217727, 1061158911, 4294910143, 4294901759, 4294901760, 262143, 536870911, 8388607, 4160749567, 4294918143, 65535, 67043328, 2281701374, 4294967264, 2097151, 131071, 4294902783, 4194303, 255, 67108863, 4294967039, 511, 524287, 63, 127, 3238002687, 4294549487, 4290772991, 33554431, 4294901888, 4286578687, 67043329, 4294770687, 67043583, 4294836223, 4294901775, 2047999, 67043343, 67051519, 2147483648, 4292870143, 4294934527, 4294966783, 4294959104, 16383, 32767, 67047423, 4294967279, 262083, 20511, 58720255, 493567, 1023, 603979775, 65536, 602799615, 805044223, 4294965206, 8191, 1031749119, 4294917631, 2134769663, 4286578493, 4282253311, 4294942719, 33540095, 4294905855, 15, 2868854591, 1608515583, 265232348, 534519807, 2147614720, 4294934528, 1060109444, 4093640016, 17376, 2139062143, 224, 4169138175, 4294909951, 4286578688, 4294967292, 4294965759, 4294836228, 4294966272, 4294967280, 32768, 8289918, 4294934399, 4294915071, 4294965375, 1602223615, 4294967259, 4294443008, 268369920, 4292804608, 4294967232, 486341884, 4294963199, 3087007615, 1073692671, 4128527, 4279238655, 4294902015, 4160684047, 4290246655, 469499899, 4294967231, 4294966591, 2445279231, 3670015, 31, 197631, 4294967288, 16777215, 4294705151, 3221208447, 4294902271, 4294549472, 4294921215, 4095, 4285526655, 4294966527, 1024, 4294705152, 4294966143, 64, 4294966719, 4292935679, 3774873592, 4194303999, 1877934080, 262655, 2555904, 4294902256, 536807423, 67043839, 3758096383, 3959414372, 3755993023, 2080374783, 4294835295, 4294967167, 4160749565, 4087, 8323075, 2147446655, 184024726, 2862017156, 1593309078, 268434431, 268434414, 4294901761]), Un = (t) => (Ue[(t >>> 5) + 0] >>> t & 31 & 1) !== 0, Xe = (t) => (Ue[(t >>> 5) + 34816] >>> t & 31 & 1) !== 0, V = [
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    1032,
    0,
    0,
    2056,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    8192,
    0,
    3,
    0,
    0,
    8192,
    0,
    0,
    0,
    256,
    0,
    33024,
    0,
    0,
    242,
    242,
    114,
    114,
    114,
    114,
    114,
    114,
    594,
    594,
    0,
    0,
    16384,
    0,
    16384,
    0,
    0,
    67,
    67,
    67,
    67,
    67,
    67,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    3,
    0,
    1,
    0,
    0,
    4099,
    0,
    71,
    71,
    71,
    71,
    71,
    71,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    7,
    16384,
    0,
    16384,
    0,
    0
  ], Xn = [
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    1,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    0,
    0,
    0,
    0,
    1,
    0,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    0,
    0,
    0,
    0,
    0
  ], Je = [
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    1,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    0,
    0,
    0,
    0,
    0,
    0,
    0,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    0,
    0,
    0,
    0,
    1,
    0,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    1,
    0,
    0,
    0,
    0,
    0
  ];
  function Rt(t) {
    return t <= 127 ? Xn[t] > 0 : Xe(t);
  }
  function wt(t) {
    return t <= 127 ? Je[t] > 0 : Un(t) || t === 8204 || t === 8205;
  }
  function m(t) {
    return t.column++, t.currentChar = t.source.charCodeAt(++t.index);
  }
  function ue(t) {
    let e = t.currentChar;
    if ((e & 64512) !== 55296)
      return 0;
    let n = t.source.charCodeAt(t.index + 1);
    return (n & 64512) !== 56320 ? 0 : 65536 + ((e & 1023) << 10) + (n & 1023);
  }
  function fe(t, e) {
    t.currentChar = t.source.charCodeAt(++t.index), t.flags |= 1, (e & 4) === 0 && (t.column = 0, t.line++);
  }
  function ut(t) {
    t.flags |= 1, t.currentChar = t.source.charCodeAt(++t.index), t.column = 0, t.line++;
  }
  function Jn(t) {
    return t === 160 || t === 65279 || t === 133 || t === 5760 || t >= 8192 && t <= 8203 || t === 8239 || t === 8287 || t === 12288 || t === 8201 || t === 65519;
  }
  function z(t) {
    return t < 65 ? t - 48 : t - 65 + 10 & 15;
  }
  function qn(t) {
    switch (t) {
      case 134283266:
        return "NumericLiteral";
      case 134283267:
        return "StringLiteral";
      case 86021:
      case 86022:
        return "BooleanLiteral";
      case 86023:
        return "NullLiteral";
      case 65540:
        return "RegularExpression";
      case 67174408:
      case 67174409:
      case 132:
        return "TemplateLiteral";
      default:
        return (t & 143360) === 143360 ? "Identifier" : (t & 4096) === 4096 ? "Keyword" : "Punctuator";
    }
  }
  var qe = ["SingleLine", "MultiLine", "HTMLOpen", "HTMLClose", "HashbangComment"];
  function vn(t) {
    let { source: e } = t;
    t.currentChar === 35 && e.charCodeAt(t.index + 1) === 33 && (m(t), m(t), ce(t, e, 0, 4, t.tokenStart));
  }
  function Be(t, e, n, i, o, l) {
    return i & 2 && t.report(0), ce(t, e, n, o, l);
  }
  function ce(t, e, n, i, o) {
    let { index: l } = t;
    for (t.tokenIndex = t.index, t.tokenLine = t.line, t.tokenColumn = t.column; t.index < t.end; ) {
      if (V[t.currentChar] & 8) {
        let u = t.currentChar === 13;
        ut(t), u && t.index < t.end && t.currentChar === 10 && (t.currentChar = e.charCodeAt(++t.index));
        break;
      } else if ((t.currentChar ^ 8232) <= 1) {
        ut(t);
        break;
      }
      m(t), t.tokenIndex = t.index, t.tokenLine = t.line, t.tokenColumn = t.column;
    }
    if (t.options.onComment) {
      let u = {
        start: {
          line: o.line,
          column: o.column
        },
        end: {
          line: t.tokenLine,
          column: t.tokenColumn
        }
      };
      t.options.onComment(qe[i & 255], e.slice(l, t.tokenIndex), o.index, t.tokenIndex, u);
    }
    return n | 1;
  }
  function zn(t, e, n) {
    let { index: i } = t;
    for (; t.index < t.end; )
      if (t.currentChar < 43) {
        let o = !1;
        for (; t.currentChar === 42; )
          if (o || (n &= -5, o = !0), m(t) === 47) {
            if (m(t), t.options.onComment) {
              let l = {
                start: {
                  line: t.tokenLine,
                  column: t.tokenColumn
                },
                end: {
                  line: t.line,
                  column: t.column
                }
              };
              t.options.onComment(qe[1], e.slice(i, t.index - 2), i - 2, t.index, l);
            }
            return t.tokenIndex = t.index, t.tokenLine = t.line, t.tokenColumn = t.column, n;
          }
        if (o)
          continue;
        V[t.currentChar] & 8 ? t.currentChar === 13 ? (n |= 5, ut(t)) : (fe(t, n), n = n & -5 | 1) : m(t);
      } else (t.currentChar ^ 8232) <= 1 ? (n = n & -5 | 1, ut(t)) : (n &= -5, m(t));
    t.report(18);
  }
  var _n = {
    0: "Unexpected token",
    30: "Unexpected token: '%0'",
    1: "Octal escape sequences are not allowed in strict mode",
    2: "Octal escape sequences are not allowed in template strings",
    3: "\\8 and \\9 are not allowed in template strings",
    4: "Private identifier #%0 is not defined",
    5: "Illegal Unicode escape sequence",
    6: "Invalid code point %0",
    7: "Invalid hexadecimal escape sequence",
    9: "Octal literals are not allowed in strict mode",
    8: "Decimal integer literals with a leading zero are forbidden in strict mode",
    10: "Expected number in radix %0",
    153: "Invalid left-hand side assignment to a destructible right-hand side",
    11: "Non-number found after exponent indicator",
    12: "Invalid BigIntLiteral",
    13: "No identifiers allowed directly after numeric literal",
    14: "Escapes \\8 or \\9 are not syntactically valid escapes",
    15: "Escapes \\8 or \\9 are not allowed in strict mode",
    16: "Unterminated string literal",
    17: "Unterminated template literal",
    18: "Multiline comment was not closed properly",
    19: "The identifier contained dynamic unicode escape that was not closed",
    20: "Illegal character '%0'",
    21: "Missing hexadecimal digits",
    22: "Invalid implicit octal",
    23: "Invalid line break in string literal",
    24: "Only unicode escapes are legal in identifier names",
    25: "Expected '%0'",
    26: "Invalid left-hand side in assignment",
    27: "Invalid left-hand side in async arrow",
    28: 'Calls to super must be in the "constructor" method of a class expression or class declaration that has a superclass',
    29: "Member access on super must be in a method",
    31: "Await expression not allowed in formal parameter",
    32: "Yield expression not allowed in formal parameter",
    95: "Unexpected token: 'escaped keyword'",
    33: "Unary expressions as the left operand of an exponentiation expression must be disambiguated with parentheses",
    125: "Async functions can only be declared at the top level or inside a block",
    34: "Unterminated regular expression",
    35: "Unexpected regular expression flag",
    36: "Duplicate regular expression flag '%0'",
    37: "%0 functions must have exactly %1 argument%2",
    38: "Setter function argument must not be a rest parameter",
    39: "%0 declaration must have a name in this context",
    40: "Function name may not contain any reserved words or be eval or arguments in strict mode",
    41: "The rest operator is missing an argument",
    42: "A getter cannot be a generator",
    43: "A setter cannot be a generator",
    44: "A computed property name must be followed by a colon or paren",
    136: "Object literal keys that are strings or numbers must be a method or have a colon",
    46: "Found `* async x(){}` but this should be `async * x(){}`",
    45: "Getters and setters can not be generators",
    47: "'%0' can not be generator method",
    48: "No line break is allowed after '=>'",
    49: "The left-hand side of the arrow can only be destructed through assignment",
    50: "The binding declaration is not destructible",
    51: "Async arrow can not be followed by new expression",
    52: "Classes may not have a static property named 'prototype'",
    53: "Class constructor may not be a %0",
    54: "Duplicate constructor method in class",
    55: "Invalid increment/decrement operand",
    56: "Invalid use of `new` keyword on an increment/decrement expression",
    57: "`=>` is an invalid assignment target",
    58: "Rest element may not have a trailing comma",
    59: "Missing initializer in %0 declaration",
    60: "'for-%0' loop head declarations can not have an initializer",
    61: "Invalid left-hand side in for-%0 loop: Must have a single binding",
    62: "Invalid shorthand property initializer",
    63: "Property name __proto__ appears more than once in object literal",
    64: "Let is disallowed as a lexically bound name",
    65: "Invalid use of '%0' inside new expression",
    66: "Illegal 'use strict' directive in function with non-simple parameter list",
    67: 'Identifier "let" disallowed as left-hand side expression in strict mode',
    68: "Illegal continue statement",
    69: "Illegal break statement",
    70: "Cannot have `let[...]` as a var name in strict mode",
    71: "Invalid destructuring assignment target",
    72: "Rest parameter may not have a default initializer",
    73: "The rest argument must the be last parameter",
    74: "Invalid rest argument",
    76: "In strict mode code, functions can only be declared at top level or inside a block",
    77: "In non-strict mode code, functions can only be declared at top level, inside a block, or as the body of an if statement",
    78: "Without web compatibility enabled functions can not be declared at top level, inside a block, or as the body of an if statement",
    79: "Class declaration can't appear in single-statement context",
    80: "Invalid left-hand side in for-%0",
    81: "Invalid assignment in for-%0",
    82: "for await (... of ...) is only valid in async functions and async generators",
    83: "The first token after the template expression should be a continuation of the template",
    85: "`let` declaration not allowed here and `let` cannot be a regular var name in strict mode",
    84: "`let \n [` is a restricted production at the start of a statement",
    86: "Catch clause requires exactly one parameter, not more (and no trailing comma)",
    87: "Catch clause parameter does not support default values",
    88: "Missing catch or finally after try",
    89: "More than one default clause in switch statement",
    90: "Illegal newline after throw",
    91: "Strict mode code may not include a with statement",
    92: "Illegal return statement",
    93: "The left hand side of the for-header binding declaration is not destructible",
    94: "new.target only allowed within functions or static blocks",
    96: "'#' not followed by identifier",
    102: "Invalid keyword",
    101: "Can not use 'let' as a class name",
    100: "'A lexical declaration can't define a 'let' binding",
    99: "Can not use `let` as variable name in strict mode",
    97: "'%0' may not be used as an identifier in this context",
    98: "Await is only valid in async functions",
    103: "The %0 keyword can only be used with the module goal",
    104: "Unicode codepoint must not be greater than 0x10FFFF",
    105: "%0 source must be string",
    106: "Only a identifier or string can be used to indicate alias",
    107: "Only '*' or '{...}' can be imported after default",
    108: "'import defer' must be followed by a namespace import",
    109: "'import source' must be followed by a default import",
    110: "Trailing decorator may be followed by method",
    111: "Decorators can't be used with a constructor",
    112: "Can not use `await` as identifier in module or async func",
    113: "Can not use `await` as identifier in module",
    114: "HTML comments are only allowed with web compatibility (Annex B)",
    115: "The identifier 'let' must not be in expression position in strict mode",
    116: "Cannot assign to `eval` and `arguments` in strict mode",
    117: "The left-hand side of a for-of loop may not start with 'let'",
    118: "Block body arrows can not be immediately invoked without a group",
    119: "Block body arrows can not be immediately accessed without a group",
    120: "Unexpected strict mode reserved word",
    121: "Unexpected eval or arguments in strict mode",
    122: "Decorators must not be followed by a semicolon",
    123: "Calling delete on expression not allowed in strict mode",
    124: "Pattern can not have a tail",
    126: "Can not have a `yield` expression on the left side of a ternary",
    127: "An arrow function can not have a postfix update operator",
    128: "Invalid object literal key character after generator star",
    129: "Private fields can not be deleted",
    131: "Classes may not have a field called constructor",
    130: "Classes may not have a private element named constructor",
    132: "A class field initializer or static block may not contain arguments",
    133: "Generators can only be declared at the top level or inside a block",
    134: "Async methods are a restricted production and cannot have a newline following it",
    135: "Unexpected character after object literal property name",
    137: "Invalid key token",
    138: "Label '%0' has already been declared",
    139: "Label '%0' does not denote an iteration statement",
    140: "Undefined label '%0'",
    141: "Trailing comma is disallowed inside import(...) arguments",
    142: "Invalid binding in JSON import",
    143: "import() requires exactly one argument",
    144: "Cannot use new with import(...)",
    145: "... is not allowed in import()",
    146: "Expected '=>'",
    147: "Duplicate binding '%0'",
    148: "Duplicate private identifier #%0",
    149: "Cannot export a duplicate name '%0'",
    152: "Duplicate %0 for-binding",
    150: "Exported binding '%0' needs to refer to a top-level declared variable",
    151: "Unexpected private field",
    155: "Numeric separators are not allowed at the end of numeric literals",
    154: "Only one underscore is allowed as numeric separator",
    156: "JSX value should be either an expression or a quoted JSX text",
    157: "Expected corresponding JSX closing tag for %0",
    158: "Adjacent JSX elements must be wrapped in an enclosing tag",
    159: "JSX attributes must only be assigned a non-empty 'expression'",
    160: "'%0' has already been declared",
    161: "'%0' shadowed a catch clause binding",
    162: "Dot property must be an identifier",
    163: "Encountered invalid input after spread/rest argument",
    164: "Catch without try",
    165: "Finally without try",
    166: "Expected corresponding closing tag for JSX fragment",
    167: "Coalescing and logical operators used together in the same expression must be disambiguated with parentheses",
    168: "Invalid tagged template on optional chain",
    169: "Invalid optional chain from super property",
    170: "Invalid optional chain from new expression",
    171: 'Cannot use "import.meta" outside a module',
    172: "Leading decorators must be attached to a class declaration",
    173: "An export name cannot include a lone surrogate",
    174: "A string literal cannot be used as an exported binding without `from`",
    175: "Private fields can't be accessed on super",
    176: "The only valid meta property for import is 'import.meta'",
    177: "'import.meta' must not contain escaped characters",
    178: 'cannot use "await" as identifier inside an async function',
    179: 'cannot use "await" in static blocks',
    180: "Unexpected token `}`. Did you mean `&rbrace;` or `{'}'}`?",
    181: "Unexpected token `>`. Did you mean `&gt;` or `{'>'}`?"
  }, D = class extends SyntaxError {
    constructor(n, i, o, ...l) {
      let u = _n[o].replaceAll(/%(\d+)/g, (c, s) => l[s]), f = "[" + n.line + ":" + n.column + "-" + i.line + ":" + i.column + "]: " + u;
      super(f);
      L(this, "start");
      L(this, "end");
      L(this, "range");
      L(this, "loc");
      L(this, "description");
      this.start = n.index, this.end = i.index, this.range = [n.index, i.index], this.loc = {
        start: { line: n.line, column: n.column },
        end: { line: i.line, column: i.column }
      }, this.description = u;
    }
  };
  var P = [
    "end of source",
    "identifier",
    "number",
    "string",
    "regular expression",
    "false",
    "true",
    "null",
    "template continuation",
    "template tail",
    "=>",
    "(",
    "{",
    ".",
    "...",
    "}",
    ")",
    ";",
    ",",
    "[",
    "]",
    ":",
    "?",
    "'",
    '"',
    "++",
    "--",
    "=",
    "<<=",
    ">>=",
    ">>>=",
    "**=",
    "+=",
    "-=",
    "*=",
    "/=",
    "%=",
    "^=",
    "|=",
    "&=",
    "||=",
    "&&=",
    "??=",
    "typeof",
    "delete",
    "void",
    "!",
    "~",
    "+",
    "-",
    "in",
    "instanceof",
    "*",
    "%",
    "/",
    "**",
    "&&",
    "||",
    "===",
    "!==",
    "==",
    "!=",
    "<=",
    ">=",
    "<",
    ">",
    "<<",
    ">>",
    ">>>",
    "&",
    "|",
    "^",
    "var",
    "let",
    "const",
    "break",
    "case",
    "catch",
    "class",
    "continue",
    "debugger",
    "default",
    "do",
    "else",
    "export",
    "extends",
    "finally",
    "for",
    "function",
    "if",
    "import",
    "new",
    "return",
    "super",
    "switch",
    "this",
    "throw",
    "try",
    "while",
    "with",
    "implements",
    "interface",
    "package",
    "private",
    "protected",
    "public",
    "static",
    "yield",
    "as",
    "async",
    "await",
    "constructor",
    "get",
    "set",
    "accessor",
    "from",
    "of",
    "using",
    "enum",
    "eval",
    "arguments",
    "escaped keyword",
    "escaped future reserved keyword",
    "reserved if strict",
    "#",
    "BigIntLiteral",
    "??",
    "?.",
    "WhiteSpace",
    "Illegal",
    "LineTerminator",
    "PrivateField",
    "Template",
    "@",
    "target",
    "meta",
    "LineFeed",
    "Escaped",
    "JSXText"
  ], de = /* @__PURE__ */ new Map([
    ["this", 86111],
    ["function", 86104],
    ["if", 20569],
    ["return", 20572],
    ["var", 86088],
    ["else", 20563],
    ["for", 20567],
    ["new", 86107],
    ["in", 8673330],
    ["typeof", 16863275],
    ["while", 20578],
    ["case", 20556],
    ["break", 20555],
    ["try", 20577],
    ["catch", 20557],
    ["delete", 16863276],
    ["throw", 86112],
    ["switch", 86110],
    ["continue", 20559],
    ["default", 20561],
    ["instanceof", 8411187],
    ["do", 20562],
    ["void", 16863277],
    ["finally", 20566],
    ["async", 209005],
    ["await", 209006],
    ["class", 86094],
    ["const", 86090],
    ["constructor", 209007],
    ["debugger", 20560],
    ["export", 20564],
    ["extends", 20565],
    ["false", 86021],
    ["from", 209011],
    ["get", 209008],
    ["implements", 36964],
    ["import", 86106],
    ["interface", 36965],
    ["let", 241737],
    ["null", 86023],
    ["of", 471156],
    ["using", 209013],
    ["package", 36966],
    ["private", 36967],
    ["protected", 36968],
    ["public", 36969],
    ["set", 209009],
    ["static", 36970],
    ["super", 86109],
    ["true", 86022],
    ["with", 20579],
    ["yield", 241771],
    ["enum", 86134],
    ["eval", 537079927],
    ["as", 77932],
    ["arguments", 537079928],
    ["target", 209030],
    ["meta", 209031],
    ["accessor", 209010]
  ]), ve = [...de.keys()].map((t) => t.length), ze = Math.min(...ve), _e = Math.max(...ve);
  function Fe(t, e, n) {
    for (; Je[m(t)]; )
      ;
    if (t.tokenValue = t.source.slice(t.tokenIndex, t.index), t.currentChar === 92 || t.currentChar > 126)
      return ge(t, e, 0, n);
    let i = t.index - t.tokenIndex;
    return i < ze || i > _e ? 208897 : de.get(t.tokenValue) ?? 208897;
  }
  function $n(t, e) {
    let n = $e(t);
    return Rt(n) || t.report(5), t.tokenValue = String.fromCodePoint(n), ge(t, e, 1, V[n] & 4);
  }
  function ge(t, e, n, i) {
    let o = t.index;
    for (; t.index < t.end; )
      if (t.currentChar === 92) {
        t.tokenValue += t.source.slice(o, t.index), n = 1;
        let u = $e(t);
        wt(u) || t.report(5), i = i && V[u] & 4, t.tokenValue += String.fromCodePoint(u), o = t.index;
      } else {
        let u = ue(t);
        if (u > 0)
          wt(u) || t.report(20, String.fromCodePoint(u)), t.currentChar = u, t.index++, t.column++;
        else if (!wt(t.currentChar))
          break;
        m(t);
      }
    t.index <= t.end && (t.tokenValue += t.source.slice(o, t.index));
    let { length: l } = t.tokenValue;
    if (i && l >= ze && l <= _e) {
      let u = de.get(t.tokenValue);
      return u === void 0 ? 208897 | (n ? -2147483648 : 0) : n ? u === 209006 ? (e & 2050) === 0 ? u | -2147483648 : -2147483527 : e & 1 ? u === 36970 || (u & 36864) === 36864 ? -2147483526 : (u & 20480) === 20480 ? e & 262144 && (e & 8) === 0 ? u | -2147483648 : -2147483527 : -2147274629 : e & 262144 && (e & 8) === 0 && (u & 20480) === 20480 ? u | -2147483648 : u === 241771 ? e & 262144 ? -2147274629 : e & 1024 ? -2147483527 : u | -2147483648 : u === 209005 ? -2147274629 : (u & 36864) === 36864 ? u | 12288 | -2147483648 : -2147483527 : u;
    }
    return 208897 | (n ? -2147483648 : 0);
  }
  function Yn(t) {
    let e = m(t);
    if (e === 92)
      return 131;
    let n = ue(t);
    return n && (e = n), Rt(e) || t.report(96), 131;
  }
  function $e(t) {
    return t.source.charCodeAt(t.index + 1) !== 117 && t.report(5), t.currentChar = t.source.charCodeAt(t.index += 2), t.column += 2, Wn(t);
  }
  function Wn(t) {
    let e = 0, n = t.currentChar;
    if (n === 123) {
      let u = t.index - 2;
      for (; V[m(t)] & 64; )
        if (e = e << 4 | z(t.currentChar), e > 1114111)
          throw new D({ index: u, line: t.line, column: t.column }, t.currentLocation, 104);
      if (t.currentChar !== 125)
        throw new D({ index: u, line: t.line, column: t.column }, t.currentLocation, 7);
      return m(t), e;
    }
    (V[n] & 64) === 0 && t.report(7);
    let i = t.source.charCodeAt(t.index + 1);
    (V[i] & 64) === 0 && t.report(7);
    let o = t.source.charCodeAt(t.index + 2);
    (V[o] & 64) === 0 && t.report(7);
    let l = t.source.charCodeAt(t.index + 3);
    return (V[l] & 64) === 0 && t.report(7), e = z(n) << 12 | z(i) << 8 | z(o) << 4 | z(l), t.currentChar = t.source.charCodeAt(t.index += 4), t.column += 4, e;
  }
  function Me(t, e, n) {
    let i = t.currentChar, o = 0, l = 9, u = n & 64 ? 0 : 1, f = 0, c = 0;
    if (n & 64)
      o = "." + Pt(t, i), i = t.currentChar, i === 110 && t.report(12);
    else {
      if (i === 48)
        if (i = m(t), (i | 32) === 120) {
          for (n = 136, i = m(t); V[i] & 4160; ) {
            if (i === 95) {
              c || t.report(154), c = 0, i = m(t);
              continue;
            }
            c = 1, o = o * 16 + z(i), f++, i = m(t);
          }
          (f === 0 || !c) && t.report(f === 0 ? 21 : 155);
        } else if ((i | 32) === 111) {
          for (n = 132, i = m(t); V[i] & 4128; ) {
            if (i === 95) {
              c || t.report(154), c = 0, i = m(t);
              continue;
            }
            c = 1, o = o * 8 + (i - 48), f++, i = m(t);
          }
          (f === 0 || !c) && t.report(f === 0 ? 0 : 155);
        } else if ((i | 32) === 98) {
          for (n = 130, i = m(t); V[i] & 4224; ) {
            if (i === 95) {
              c || t.report(154), c = 0, i = m(t);
              continue;
            }
            c = 1, o = o * 2 + (i - 48), f++, i = m(t);
          }
          (f === 0 || !c) && t.report(f === 0 ? 0 : 155);
        } else if (V[i] & 32)
          for (e & 1 && t.report(1), n = 1; V[i] & 16; ) {
            if (V[i] & 512) {
              n = 32, u = 0;
              break;
            }
            o = o * 8 + (i - 48), i = m(t);
          }
        else V[i] & 512 ? (e & 1 && t.report(1), t.flags |= 64, n = 32) : i === 95 && t.report(0);
      if (n & 48) {
        if (u) {
          for (; l >= 0 && V[i] & 4112; ) {
            if (i === 95) {
              if (i = m(t), i === 95 || n & 32)
                throw new D(t.currentLocation, { index: t.index + 1, line: t.line, column: t.column }, 154);
              c = 1;
              continue;
            }
            c = 0, o = 10 * o + (i - 48), i = m(t), --l;
          }
          if (c)
            throw new D(t.currentLocation, { index: t.index + 1, line: t.line, column: t.column }, 155);
          if (l >= 0 && !Rt(i) && i !== 46)
            return t.tokenValue = o, t.options.raw && (t.tokenRaw = t.source.slice(t.tokenIndex, t.index)), 134283266;
        }
        o += Pt(t, i), i = t.currentChar, i === 46 && (m(t) === 95 && t.report(0), n = 64, o += "." + Pt(t, t.currentChar), i = t.currentChar);
      }
    }
    let s = t.index, g = 0;
    if (i === 110 && n & 128)
      g = 1, i = m(t);
    else if ((i | 32) === 101) {
      i = m(t), V[i] & 256 && (i = m(t));
      let { index: d } = t;
      (V[i] & 16) === 0 && t.report(11), o += t.source.substring(s, d) + Pt(t, i), i = t.currentChar;
    }
    return (t.index < t.end && V[i] & 16 || Rt(i)) && t.report(13), g ? (t.tokenRaw = t.source.slice(t.tokenIndex, t.index), t.tokenValue = BigInt(t.tokenRaw.slice(0, -1).replaceAll("_", "")), 134283389) : (t.tokenValue = n & 15 ? o : n & 32 ? parseFloat(t.source.substring(t.tokenIndex, t.index)) : +o, t.options.raw && (t.tokenRaw = t.source.slice(t.tokenIndex, t.index)), 134283266);
  }
  function Pt(t, e) {
    let n = 0, i = t.index, o = "";
    for (; V[e] & 4112; ) {
      if (e === 95) {
        let { index: l } = t;
        if (e = m(t), e === 95)
          throw new D(t.currentLocation, { index: t.index + 1, line: t.line, column: t.column }, 154);
        n = 1, o += t.source.substring(i, l), i = t.index;
        continue;
      }
      n = 0, e = m(t);
    }
    if (n)
      throw new D(t.currentLocation, { index: t.index + 1, line: t.line, column: t.column }, 155);
    return o + t.source.substring(i, t.index);
  }
  var p;
  (function(t) {
    t[t.Empty = 0] = "Empty", t[t.Escape = 1] = "Escape", t[t.Class = 2] = "Class";
  })(p || (p = {}));
  var R;
  (function(t) {
    t[t.Empty = 0] = "Empty", t[t.IgnoreCase = 1] = "IgnoreCase", t[t.Global = 2] = "Global", t[t.Multiline = 4] = "Multiline", t[t.Unicode = 16] = "Unicode", t[t.Sticky = 8] = "Sticky", t[t.DotAll = 32] = "DotAll", t[t.Indices = 64] = "Indices", t[t.UnicodeSets = 128] = "UnicodeSets";
  })(R || (R = {}));
  function Hn(t) {
    let e = t.index, n = p.Empty;
    t: for (; ; ) {
      let s = t.currentChar;
      if (m(t), n & p.Escape)
        n &= ~p.Escape;
      else
        switch (s) {
          case 47:
            if (n)
              break;
            break t;
          case 92:
            n |= p.Escape;
            break;
          case 91:
            n |= p.Class;
            break;
          case 93:
            n &= p.Escape;
            break;
        }
      if ((s === 13 || s === 10 || s === 8232 || s === 8233) && t.report(34), t.index >= t.source.length)
        return t.report(34);
    }
    let i = t.index - 1, o = R.Empty, l = t.currentChar, { index: u } = t;
    for (; wt(l); ) {
      switch (l) {
        case 103:
          o & R.Global && t.report(36, "g"), o |= R.Global;
          break;
        case 105:
          o & R.IgnoreCase && t.report(36, "i"), o |= R.IgnoreCase;
          break;
        case 109:
          o & R.Multiline && t.report(36, "m"), o |= R.Multiline;
          break;
        case 117:
          o & R.Unicode && t.report(36, "u"), o & R.UnicodeSets && t.report(36, "vu"), o |= R.Unicode;
          break;
        case 118:
          o & R.Unicode && t.report(36, "uv"), o & R.UnicodeSets && t.report(36, "v"), o |= R.UnicodeSets;
          break;
        case 121:
          o & R.Sticky && t.report(36, "y"), o |= R.Sticky;
          break;
        case 115:
          o & R.DotAll && t.report(36, "s"), o |= R.DotAll;
          break;
        case 100:
          o & R.Indices && t.report(36, "d"), o |= R.Indices;
          break;
        default:
          t.report(35);
      }
      l = m(t);
    }
    let f = t.source.slice(u, t.index), c = t.source.slice(e, i);
    return t.tokenRegExp = { pattern: c, flags: f }, t.options.raw && (t.tokenRaw = t.source.slice(t.tokenIndex, t.index)), t.tokenValue = Kn(t, c, f), 65540;
  }
  function Kn(t, e, n) {
    try {
      return new RegExp(e, n);
    } catch {
      if (!t.options.validateRegex)
        return null;
      t.report(34);
    }
  }
  function Zn(t, e, n) {
    let { index: i } = t, o = "", l = m(t), u = t.index;
    for (; (V[l] & 8) === 0; ) {
      if (l === n)
        return o += t.source.slice(u, t.index), m(t), t.options.raw && (t.tokenRaw = t.source.slice(i, t.index)), t.tokenValue = o, 134283267;
      if ((l & 8) === 8 && l === 92) {
        if (o += t.source.slice(u, t.index), l = m(t), l < 127 || l === 8232 || l === 8233) {
          let f = Ye(t, e, l);
          f >= 0 ? o += String.fromCodePoint(f) : We(t, f, 0);
        } else
          o += String.fromCodePoint(l);
        u = t.index + 1;
      } else (l === 8232 || l === 8233) && (t.column = -1, t.line++);
      t.index >= t.end && t.report(16), l = m(t);
    }
    t.report(16);
  }
  function Ye(t, e, n, i = 0) {
    switch (n) {
      case 98:
        return 8;
      case 102:
        return 12;
      case 114:
        return 13;
      case 110:
        return 10;
      case 116:
        return 9;
      case 118:
        return 11;
      case 13:
        if (t.index < t.end) {
          let o = t.source.charCodeAt(t.index + 1);
          o === 10 && (t.index = t.index + 1, t.currentChar = o);
        }
      case 10:
      case 8232:
      case 8233:
        return t.column = -1, t.line++, -1;
      case 48:
      case 49:
      case 50:
      case 51: {
        let o = n - 48, l = t.index + 1, u = t.column + 1;
        if (l < t.end) {
          let f = t.source.charCodeAt(l);
          if ((V[f] & 32) === 0) {
            if (o !== 0 || V[f] & 512) {
              if (e & 1 || i)
                return -2;
              t.flags |= 64;
            }
          } else {
            if (e & 1 || i)
              return -2;
            if (t.currentChar = f, o = o << 3 | f - 48, l++, u++, l < t.end) {
              let c = t.source.charCodeAt(l);
              V[c] & 32 && (t.currentChar = c, o = o << 3 | c - 48, l++, u++);
            }
            t.flags |= 64;
          }
          t.index = l - 1, t.column = u - 1;
        }
        return o;
      }
      case 52:
      case 53:
      case 54:
      case 55: {
        if (i || e & 1)
          return -2;
        let o = n - 48, l = t.index + 1, u = t.column + 1;
        if (l < t.end) {
          let f = t.source.charCodeAt(l);
          V[f] & 32 && (o = o << 3 | f - 48, t.currentChar = f, t.index = l, t.column = u);
        }
        return t.flags |= 64, o;
      }
      case 120: {
        let o = m(t);
        if ((V[o] & 64) === 0)
          return -4;
        let l = z(o), u = m(t);
        if ((V[u] & 64) === 0)
          return -4;
        let f = z(u);
        return l << 4 | f;
      }
      case 117: {
        let o = m(t);
        if (t.currentChar === 123) {
          let l = 0, u = 0;
          for (; (V[m(t)] & 64) !== 0; ) {
            if (l = l << 4 | z(t.currentChar), l > 1114111)
              return -5;
            u++;
          }
          return u === 0 || t.currentChar < 1 || t.currentChar !== 125 ? -4 : l;
        } else {
          if ((V[o] & 64) === 0)
            return -4;
          let l = t.source.charCodeAt(t.index + 1);
          if ((V[l] & 64) === 0)
            return -4;
          let u = t.source.charCodeAt(t.index + 2);
          if ((V[u] & 64) === 0)
            return -4;
          let f = t.source.charCodeAt(t.index + 3);
          return (V[f] & 64) === 0 ? -4 : (t.index += 3, t.column += 3, t.currentChar = t.source.charCodeAt(t.index), z(o) << 12 | z(l) << 8 | z(u) << 4 | z(f));
        }
      }
      case 56:
      case 57:
        if (i || e & 1)
          return -3;
        t.flags |= 4096;
      default:
        return n;
    }
  }
  function We(t, e, n) {
    switch (e) {
      case -1:
        return;
      case -2:
        t.report(n ? 2 : 1);
      case -3:
        t.report(n ? 3 : 14);
      case -4:
        t.report(7);
      case -5:
        t.report(104);
    }
  }
  function He(t, e) {
    let { index: n } = t, i = 67174409, o = "", l = !1, u = m(t);
    for (; u !== 96; ) {
      if (u === 36 && t.source.charCodeAt(t.index + 1) === 123) {
        m(t), i = 67174408;
        break;
      } else if (u === 92)
        if (u = m(t), u === 13 && (l = !0), u > 126 && u !== 8232 && u !== 8233)
          o += String.fromCodePoint(u);
        else {
          let { index: c, line: s, column: g } = t, d = Ye(t, e | 1, u, 1);
          if (d >= 0)
            o += String.fromCodePoint(d);
          else if (d !== -1 && e & 64) {
            t.index = c, t.line = s, t.column = g, o = null, u = Qn(t, u, () => {
              l = !0;
            }), u < 0 && (i = 67174408);
            break;
          } else
            We(t, d, 1);
        }
      else t.index < t.end && (u === 13 && (l = !0), u === 13 && t.source.charCodeAt(t.index + 1) === 10 && (t.currentChar = t.source.charCodeAt(++t.index)), u === 13 && (u = 10), ((u & 83) < 3 && u === 10 || (u ^ 8232) <= 1) && (t.column = -1, t.line++), o += String.fromCodePoint(u));
      t.index >= t.end && t.report(17), u = m(t);
    }
    m(t), t.tokenValue = o;
    let f = t.source.slice(n + 1, t.index - (i === 67174409 ? 1 : 2));
    return t.tokenRaw = l ? f.replaceAll(/\r\n?/g, `
`) : f, i;
  }
  function Qn(t, e, n) {
    for (; e !== 96; ) {
      switch (e) {
        case 13:
          n();
          break;
        case 36: {
          let i = t.index + 1;
          if (i < t.end && t.source.charCodeAt(i) === 123)
            return t.index = i, t.column++, -e;
          break;
        }
        case 10:
        case 8232:
        case 8233:
          t.column = -1, t.line++;
      }
      t.index >= t.end && t.report(17), e = m(t);
    }
    return e;
  }
  function Gn(t, e) {
    return t.index >= t.end && t.report(0), t.index--, t.column--, He(t, e);
  }
  var rn = [
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    128,
    136,
    128,
    128,
    130,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    129,
    128,
    16842798,
    134283267,
    131,
    208897,
    8391477,
    8390213,
    134283267,
    67174411,
    16,
    8391476,
    25233968,
    18,
    25233969,
    67108877,
    8457014,
    134283266,
    134283266,
    134283266,
    134283266,
    134283266,
    134283266,
    134283266,
    134283266,
    134283266,
    134283266,
    21,
    1074790417,
    8456256,
    1077936155,
    8390721,
    22,
    133,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    208897,
    69271571,
    137,
    20,
    8389959,
    208897,
    132,
    4096,
    4096,
    4096,
    4096,
    4096,
    4096,
    4096,
    208897,
    4096,
    208897,
    208897,
    4096,
    208897,
    4096,
    208897,
    4096,
    208897,
    4096,
    4096,
    4096,
    208897,
    4096,
    4096,
    208897,
    4096,
    4096,
    2162700,
    8389702,
    1074790415,
    16842799,
    129
  ];
  function k(t, e) {
    t.flags = (t.flags | 1) ^ 1, t.startIndex = t.index, t.startColumn = t.column, t.startLine = t.line, t.setToken(Ke(t, e, 0));
  }
  function Ke(t, e, n) {
    let i = t.index === 0, { source: o } = t;
    for (; t.index < t.end; ) {
      t.tokenIndex = t.index, t.tokenColumn = t.column, t.tokenLine = t.line;
      let l = t.currentChar;
      if (l <= 126) {
        let u = rn[l];
        switch (u) {
          case 67174411:
          case 16:
          case 2162700:
          case 1074790415:
          case 69271571:
          case 20:
          case 21:
          case 1074790417:
          case 18:
          case 16842799:
          case 133:
          case 129:
            return m(t), u;
          case 208897:
            return Fe(t, e, 0);
          case 4096:
            return Fe(t, e, 1);
          case 134283266:
            return Me(t, e, 144);
          case 134283267:
            return Zn(t, e, l);
          case 132:
            return He(t, e);
          case 137:
            return $n(t, e);
          case 131:
            return Yn(t);
          case 128:
            m(t);
            break;
          case 130:
            n |= 5, ut(t);
            break;
          case 136:
            fe(t, n), n = n & -5 | 1;
            break;
          case 8456256: {
            let f = m(t);
            if (t.index < t.end) {
              if (f === 60)
                return t.index < t.end && m(t) === 61 ? (m(t), 4194332) : 8390978;
              if (f === 61)
                return m(t), 8390718;
              if (f === 33) {
                let c = t.index + 1;
                if (t.options.webcompat && !(e & 2) && c + 1 < t.end && o.charCodeAt(c) === 45 && o.charCodeAt(c + 1) == 45) {
                  t.column += 3, t.currentChar = o.charCodeAt(t.index += 3), n = Be(t, o, n, e, 2, t.tokenStart);
                  continue;
                }
                return 8456256;
              }
            }
            return 8456256;
          }
          case 1077936155: {
            m(t);
            let f = t.currentChar;
            return f === 61 ? m(t) === 61 ? (m(t), 8390458) : 8390460 : f === 62 ? (m(t), 10) : 1077936155;
          }
          case 16842798:
            return m(t) !== 61 ? 16842798 : m(t) !== 61 ? 8390461 : (m(t), 8390459);
          case 8391477:
            return m(t) !== 61 ? 8391477 : (m(t), 4194340);
          case 8391476: {
            if (m(t), t.index >= t.end)
              return 8391476;
            let f = t.currentChar;
            return f === 61 ? (m(t), 4194338) : f !== 42 ? 8391476 : m(t) !== 61 ? 8391735 : (m(t), 4194335);
          }
          case 8389959:
            return m(t) !== 61 ? 8389959 : (m(t), 4194341);
          case 25233968: {
            m(t);
            let f = t.currentChar;
            return f === 43 ? (m(t), 33619993) : f === 61 ? (m(t), 4194336) : 25233968;
          }
          case 25233969: {
            m(t);
            let f = t.currentChar;
            if (f === 45) {
              if (m(t), t.currentChar === 62 && (n & 1 || i || t.getToken() === 1048576 && t.line > 1)) {
                t.options.webcompat || t.report(114), m(t), n = Be(t, o, n, e, 3, t.tokenStart);
                continue;
              }
              return 33619994;
            }
            return f === 61 ? (m(t), 4194337) : 25233969;
          }
          case 8457014: {
            if (m(t), t.index < t.end) {
              let f = t.currentChar;
              if (f === 47) {
                m(t), n = ce(t, o, n, 0, t.tokenStart);
                continue;
              }
              if (f === 42) {
                m(t), n = zn(t, o, n);
                continue;
              }
              if (e & 32)
                return Hn(t);
              if (f === 61)
                return m(t), 4259875;
            }
            return 8457014;
          }
          case 67108877: {
            let f = m(t);
            if (f >= 48 && f <= 57)
              return Me(t, e, 80);
            if (f === 46) {
              let c = t.index + 1;
              if (c < t.end && o.charCodeAt(c) === 46)
                return t.column += 2, t.currentChar = o.charCodeAt(t.index += 2), 14;
            }
            return 67108877;
          }
          case 8389702: {
            m(t);
            let f = t.currentChar;
            return f === 124 ? (m(t), t.currentChar === 61 ? (m(t), 4718632) : 8913465) : f === 61 ? (m(t), 4194342) : 8389702;
          }
          case 8390721: {
            if (m(t), e & 1048576)
              return 8390721;
            let f = t.currentChar;
            if (f === 61)
              return m(t), 8390719;
            if (f !== 62)
              return 8390721;
            if (m(t), t.index < t.end) {
              let c = t.currentChar;
              if (c === 62)
                return m(t) === 61 ? (m(t), 4194334) : 8390980;
              if (c === 61)
                return m(t), 4194333;
            }
            return 8390979;
          }
          case 8390213: {
            m(t);
            let f = t.currentChar;
            return f === 38 ? (m(t), t.currentChar === 61 ? (m(t), 4718633) : 8913720) : f === 61 ? (m(t), 4194343) : 8390213;
          }
          case 22: {
            let f = m(t);
            if (f === 63)
              return m(t), t.currentChar === 61 ? (m(t), 4718634) : 276824446;
            if (f === 46) {
              let c = t.index + 1;
              if (c < t.end && (f = o.charCodeAt(c), !(f >= 48 && f <= 57)))
                return m(t), 67108991;
            }
            return 22;
          }
        }
      } else {
        if ((l ^ 8232) <= 1) {
          n = n & -5 | 1, ut(t);
          continue;
        }
        let u = ue(t);
        if (u > 0 && (l = u), Xe(l))
          return t.tokenValue = "", ge(t, e, 0, 0);
        if (Jn(l)) {
          m(t);
          continue;
        }
        t.report(20, String.fromCodePoint(l));
      }
    }
    return 1048576;
  }
  function X(t, e) {
    (t.flags & 1) === 0 && (t.getToken() & 1048576) !== 1048576 && t.report(30, P[t.getToken() & 255]), N(t, e, 1074790417) || t.options.onInsertedSemicolon?.(t.startIndex);
  }
  function Ze(t, e, n, i) {
    return e - n < 13 && i === "use strict" && ((t.getToken() & 1048576) === 1048576 || t.flags & 1) ? 1 : 0;
  }
  function se(t, e, n) {
    return t.getToken() !== n ? 0 : (k(t, e), 1);
  }
  function N(t, e, n) {
    return t.getToken() !== n ? !1 : (k(t, e), !0);
  }
  function T(t, e, n) {
    t.getToken() !== n && t.report(25, P[n & 255]), k(t, e);
  }
  function Z(t, e) {
    let n = e;
    switch (e.type) {
      case "ArrayExpression": {
        n.type = "ArrayPattern";
        let { elements: i } = e;
        for (let o = 0, l = i.length; o < l; ++o) {
          let u = i[o];
          u && Z(t, u);
        }
        return;
      }
      case "ObjectExpression": {
        n.type = "ObjectPattern";
        let { properties: i } = e;
        for (let o = 0, l = i.length; o < l; ++o)
          Z(t, i[o]);
        return;
      }
      case "AssignmentExpression":
        n.type = "AssignmentPattern", e.operator !== "=" && t.report(71), delete n.operator, Z(t, e.left);
        return;
      case "Property":
        Z(t, e.value);
        return;
      case "SpreadElement":
        n.type = "RestElement", Z(t, e.argument);
    }
  }
  function st(t, e, n, i, o) {
    e & 1 && ((i & 36864) === 36864 && t.report(120), !o && (i & 537079808) === 537079808 && t.report(121)), ((i & 20480) === 20480 || i === -2147483527) && t.report(102), n & 24 && (i & 255) === 73 && t.report(100), e & 2050 && i === 209006 && t.report(112), e & 1025 && i === 241771 && t.report(97, "yield");
  }
  function Qe(t, e, n) {
    e & 1 && ((n & 36864) === 36864 && t.report(120), (n & 537079808) === 537079808 && t.report(121), n === -2147483526 && t.report(95), n === -2147483527 && t.report(95)), (n & 20480) === 20480 && t.report(102), e & 2050 && (n & 2147483647) === 209006 && t.report(112), e & 1025 && (n & 2147483647) === 241771 && t.report(97, "yield");
  }
  function Ge(t, e, n) {
    return (n & 255) === 110 && (e & 2050 && t.report(112), (t.destructible & 128) === 0 && (t.firstAwaitLocation ?? (t.firstAwaitLocation = { start: t.tokenStart, end: t.currentLocation })), t.destructible |= 128), n === 241771 && e & 1024 && t.report(97, "yield"), (n & 20480) === 20480 || (n & 36864) === 36864 || n == -2147483526;
  }
  function xn(t) {
    return t.type === "MemberExpression" && t.property.type === "PrivateIdentifier";
  }
  function re(t, e, n, i) {
    let o = 0;
    for (; e; ) {
      if (e.names?.has(n))
        return i && !o && t.report(139, n), 1;
      o = e.loop ? 1 : 0, e = e.parent;
    }
    return 0;
  }
  function pn(t, e, n) {
    let i = e;
    for (; i; )
      i.names?.has(n) && t.report(138, n), i = i.parent;
    (e.names ?? (e.names = /* @__PURE__ */ new Set())).add(n);
  }
  function at(t) {
    switch (t.type) {
      case "JSXIdentifier":
        return t.name;
      case "JSXNamespacedName":
        return at(t.namespace) + ":" + t.name.name;
      case "JSXMemberExpression":
        return at(t.object) + "." + at(t.property);
    }
  }
  function mt(t, e) {
    if (t & 1025) {
      if (t & 2 && e === 209006 || t & 1024 && e === 241771)
        return !1;
      if (t & 1)
        return (e & 12288) === 12288;
    }
    return (e & 12288) === 12288 || (e & 36864) === 36864;
  }
  function Jt(t, e, n) {
    (n & 537079808) === 537079808 && (e & 1 && t.report(121), t.flags |= 512), e & 1 && (n & 255) === 73 && t.report(99), mt(e, n) || t.report(0);
  }
  var ti = new Map(Object.entries({
    quot: '"',
    amp: "&",
    apos: "'",
    lt: "<",
    gt: ">",
    nbsp: "\xA0",
    iexcl: "\xA1",
    cent: "\xA2",
    pound: "\xA3",
    curren: "\xA4",
    yen: "\xA5",
    brvbar: "\xA6",
    sect: "\xA7",
    uml: "\xA8",
    copy: "\xA9",
    ordf: "\xAA",
    laquo: "\xAB",
    not: "\xAC",
    shy: "\xAD",
    reg: "\xAE",
    macr: "\xAF",
    deg: "\xB0",
    plusmn: "\xB1",
    sup2: "\xB2",
    sup3: "\xB3",
    acute: "\xB4",
    micro: "\xB5",
    para: "\xB6",
    middot: "\xB7",
    cedil: "\xB8",
    sup1: "\xB9",
    ordm: "\xBA",
    raquo: "\xBB",
    frac14: "\xBC",
    frac12: "\xBD",
    frac34: "\xBE",
    iquest: "\xBF",
    Agrave: "\xC0",
    Aacute: "\xC1",
    Acirc: "\xC2",
    Atilde: "\xC3",
    Auml: "\xC4",
    Aring: "\xC5",
    AElig: "\xC6",
    Ccedil: "\xC7",
    Egrave: "\xC8",
    Eacute: "\xC9",
    Ecirc: "\xCA",
    Euml: "\xCB",
    Igrave: "\xCC",
    Iacute: "\xCD",
    Icirc: "\xCE",
    Iuml: "\xCF",
    ETH: "\xD0",
    Ntilde: "\xD1",
    Ograve: "\xD2",
    Oacute: "\xD3",
    Ocirc: "\xD4",
    Otilde: "\xD5",
    Ouml: "\xD6",
    times: "\xD7",
    Oslash: "\xD8",
    Ugrave: "\xD9",
    Uacute: "\xDA",
    Ucirc: "\xDB",
    Uuml: "\xDC",
    Yacute: "\xDD",
    THORN: "\xDE",
    szlig: "\xDF",
    agrave: "\xE0",
    aacute: "\xE1",
    acirc: "\xE2",
    atilde: "\xE3",
    auml: "\xE4",
    aring: "\xE5",
    aelig: "\xE6",
    ccedil: "\xE7",
    egrave: "\xE8",
    eacute: "\xE9",
    ecirc: "\xEA",
    euml: "\xEB",
    igrave: "\xEC",
    iacute: "\xED",
    icirc: "\xEE",
    iuml: "\xEF",
    eth: "\xF0",
    ntilde: "\xF1",
    ograve: "\xF2",
    oacute: "\xF3",
    ocirc: "\xF4",
    otilde: "\xF5",
    ouml: "\xF6",
    divide: "\xF7",
    oslash: "\xF8",
    ugrave: "\xF9",
    uacute: "\xFA",
    ucirc: "\xFB",
    uuml: "\xFC",
    yacute: "\xFD",
    thorn: "\xFE",
    yuml: "\xFF",
    OElig: "\u0152",
    oelig: "\u0153",
    Scaron: "\u0160",
    scaron: "\u0161",
    Yuml: "\u0178",
    fnof: "\u0192",
    circ: "\u02C6",
    tilde: "\u02DC",
    Alpha: "\u0391",
    Beta: "\u0392",
    Gamma: "\u0393",
    Delta: "\u0394",
    Epsilon: "\u0395",
    Zeta: "\u0396",
    Eta: "\u0397",
    Theta: "\u0398",
    Iota: "\u0399",
    Kappa: "\u039A",
    Lambda: "\u039B",
    Mu: "\u039C",
    Nu: "\u039D",
    Xi: "\u039E",
    Omicron: "\u039F",
    Pi: "\u03A0",
    Rho: "\u03A1",
    Sigma: "\u03A3",
    Tau: "\u03A4",
    Upsilon: "\u03A5",
    Phi: "\u03A6",
    Chi: "\u03A7",
    Psi: "\u03A8",
    Omega: "\u03A9",
    alpha: "\u03B1",
    beta: "\u03B2",
    gamma: "\u03B3",
    delta: "\u03B4",
    epsilon: "\u03B5",
    zeta: "\u03B6",
    eta: "\u03B7",
    theta: "\u03B8",
    iota: "\u03B9",
    kappa: "\u03BA",
    lambda: "\u03BB",
    mu: "\u03BC",
    nu: "\u03BD",
    xi: "\u03BE",
    omicron: "\u03BF",
    pi: "\u03C0",
    rho: "\u03C1",
    sigmaf: "\u03C2",
    sigma: "\u03C3",
    tau: "\u03C4",
    upsilon: "\u03C5",
    phi: "\u03C6",
    chi: "\u03C7",
    psi: "\u03C8",
    omega: "\u03C9",
    thetasym: "\u03D1",
    upsih: "\u03D2",
    piv: "\u03D6",
    ensp: "\u2002",
    emsp: "\u2003",
    thinsp: "\u2009",
    zwnj: "\u200C",
    zwj: "\u200D",
    lrm: "\u200E",
    rlm: "\u200F",
    ndash: "\u2013",
    mdash: "\u2014",
    lsquo: "\u2018",
    rsquo: "\u2019",
    sbquo: "\u201A",
    ldquo: "\u201C",
    rdquo: "\u201D",
    bdquo: "\u201E",
    dagger: "\u2020",
    Dagger: "\u2021",
    bull: "\u2022",
    hellip: "\u2026",
    permil: "\u2030",
    prime: "\u2032",
    Prime: "\u2033",
    lsaquo: "\u2039",
    rsaquo: "\u203A",
    oline: "\u203E",
    frasl: "\u2044",
    euro: "\u20AC",
    image: "\u2111",
    weierp: "\u2118",
    real: "\u211C",
    trade: "\u2122",
    alefsym: "\u2135",
    larr: "\u2190",
    uarr: "\u2191",
    rarr: "\u2192",
    darr: "\u2193",
    harr: "\u2194",
    crarr: "\u21B5",
    lArr: "\u21D0",
    uArr: "\u21D1",
    rArr: "\u21D2",
    dArr: "\u21D3",
    hArr: "\u21D4",
    forall: "\u2200",
    part: "\u2202",
    exist: "\u2203",
    empty: "\u2205",
    nabla: "\u2207",
    isin: "\u2208",
    notin: "\u2209",
    ni: "\u220B",
    prod: "\u220F",
    sum: "\u2211",
    minus: "\u2212",
    lowast: "\u2217",
    radic: "\u221A",
    prop: "\u221D",
    infin: "\u221E",
    ang: "\u2220",
    and: "\u2227",
    or: "\u2228",
    cap: "\u2229",
    cup: "\u222A",
    int: "\u222B",
    there4: "\u2234",
    sim: "\u223C",
    cong: "\u2245",
    asymp: "\u2248",
    ne: "\u2260",
    equiv: "\u2261",
    le: "\u2264",
    ge: "\u2265",
    sub: "\u2282",
    sup: "\u2283",
    nsub: "\u2284",
    sube: "\u2286",
    supe: "\u2287",
    oplus: "\u2295",
    otimes: "\u2297",
    perp: "\u22A5",
    sdot: "\u22C5",
    lceil: "\u2308",
    rceil: "\u2309",
    lfloor: "\u230A",
    rfloor: "\u230B",
    lang: "\u2329",
    rang: "\u232A",
    loz: "\u25CA",
    spades: "\u2660",
    clubs: "\u2663",
    hearts: "\u2665",
    diams: "\u2666"
  }));
  function xe(t) {
    return t.replaceAll(/&(?:[\da-zA-Z]+|#x[\da-fA-F]+|#\d+);/g, (e) => {
      if (e.charAt(1) === "#") {
        let i = e.charAt(2) === "x" ? parseInt(e.slice(3), 16) : parseInt(e.slice(2), 10);
        return i > 1114111 ? e : String.fromCodePoint(i);
      }
      return ti.get(e.slice(1, -1)) ?? e;
    });
  }
  function ei(t, e) {
    return t.startIndex = t.tokenIndex = t.index, t.startColumn = t.tokenColumn = t.column, t.startLine = t.tokenLine = t.line, t.setToken(V[t.currentChar] & 8192 ? ni(t) : Ke(t, e, 0)), t.getToken();
  }
  function ni(t) {
    let e = t.currentChar, n = m(t), i = t.index;
    for (; n !== e; )
      t.index >= t.end && t.report(16), n === 13 ? (t.source.charCodeAt(t.index + 1) === 10 && m(t), t.column = -1, t.line++) : (n === 10 || n === 8232 || n === 8233) && (t.column = -1, t.line++), n = m(t);
    return n !== e && t.report(16), t.tokenValue = xe(t.source.slice(i, t.index)), m(t), t.options.raw && (t.tokenRaw = t.source.slice(t.tokenIndex, t.index)), 134283267;
  }
  function kt(t) {
    if (t.startIndex = t.tokenIndex = t.index, t.startColumn = t.tokenColumn = t.column, t.startLine = t.tokenLine = t.line, t.index >= t.end) {
      t.setToken(1048576);
      return;
    }
    if (t.currentChar === 60) {
      m(t), t.setToken(8456256);
      return;
    }
    if (t.currentChar === 123) {
      m(t), t.setToken(2162700);
      return;
    }
    t.currentChar === 125 && t.report(180), t.currentChar === 62 && t.report(181);
    let e = 0, n = !1;
    for (; t.index < t.end; ) {
      let l = t.source.charCodeAt(t.index);
      if (l === 13 ? (e |= 5, n = !0, ut(t)) : l === 10 ? (fe(t, e), e = e & -5 | 1) : l === 8232 || l === 8233 ? (t.flags |= 1, t.currentChar = t.source.charCodeAt(++t.index), t.column = 0, t.line++, e = e & -5 | 1) : m(t), V[t.currentChar] & 16384)
        break;
    }
    t.tokenIndex === t.index && t.report(0);
    let i = t.source.slice(t.tokenIndex, t.index), o = n ? i.replaceAll(`\r
`, `
`) : i;
    t.options.raw && (t.tokenRaw = o), t.tokenValue = xe(o), t.setToken(138);
  }
  function xt(t) {
    if (t.getToken() & 143360) {
      let { index: e } = t, n = t.currentChar;
      for (; V[n] & 32770; )
        n = m(t);
      t.tokenValue += t.source.slice(e, t.index), t.setToken(208897, !0);
    }
    return t.getToken();
  }
  var ii = 7;
  function oi(t) {
    if (t)
      return t === !0 ? { start: !0, end: !0, range: !0 } : {
        start: t.start ?? !1,
        end: t.end ?? !1,
        range: t.range ?? !1
      };
  }
  function li(t) {
    let { features: e, next: n, ranges: i, module: o, sourceType: l, globalReturn: u, ...f } = {
      validateRegex: !0,
      features: 0,
      ...t
    };
    return n && (e |= ii), i = oi(i), o && !l && (l = "module"), u && (!l || l === "script") && (l = "commonjs"), {
      ...f,
      ranges: i,
      features: e,
      sourceType: l
    };
  }
  var pt = class {
    constructor(e, n) {
      L(this, "parser");
      L(this, "parent");
      L(this, "refs", /* @__PURE__ */ Object.create(null));
      L(this, "privateIdentifiers", /* @__PURE__ */ new Map());
      this.parser = e, this.parent = n;
    }
    addPrivateIdentifier(e, n) {
      let { privateIdentifiers: i } = this, o = n & 800;
      o & 768 || (o |= 768);
      let l = i.get(e);
      this.hasPrivateIdentifier(e) && ((l & 32) !== (o & 32) || l & o & 768) && this.parser.report(148, e), i.set(e, this.hasPrivateIdentifier(e) ? l | o : o);
    }
    addPrivateIdentifierRef(e) {
      var n;
      (n = this.refs)[e] ?? (n[e] = []), this.refs[e].push(this.parser.tokenStart);
    }
    validatePrivateIdentifierRefs() {
      var e;
      for (let n in this.refs)
        if (!this.hasPrivateIdentifier(n))
          if (this.parent)
            ((e = this.parent.refs)[n] ?? (e[n] = [])).push(...this.refs[n]);
          else {
            let { index: i, line: o, column: l } = this.refs[n][0];
            throw new D({ index: i, line: o, column: l }, { index: i + n.length, line: o, column: l + n.length }, 4, n);
          }
    }
    hasPrivateIdentifier(e) {
      return this.privateIdentifiers.has(e);
    }
  }, te = class t {
    constructor(e, n = 2, i) {
      L(this, "parser");
      L(this, "type");
      L(this, "parent");
      L(this, "scopeError");
      L(this, "variableBindings", /* @__PURE__ */ new Map());
      this.parser = e, this.type = n, this.parent = i;
    }
    createChildScope(e) {
      return new t(this.parser, e, this);
    }
    addVarOrBlock(e, n, i, o, l, u) {
      i & 4 ? this.addVarName(e, n, i, o, l) : this.addBlockName(e, n, i, o, l, u), u & 64 && this.parser.declareUnboundVariable(n);
    }
    addVarName(e, n, i, o, l) {
      let { parser: u } = this, f = this;
      for (; f && (f.type & 128) === 0; ) {
        let { variableBindings: c } = f, s = c.get(n);
        if (s && s & 248 && !(u.options.webcompat && (e & 1) === 0 && (i & 128 && s & 68 || s & 128 && i & 68)))
          throw new D(o, l, 147, n);
        if (f === this && s && s & 1 && i & 1 && f.recordScopeError(147, o, l, n), s && (s & 256 || s & 512 && !u.options.webcompat))
          throw new D(o, l, 147, n);
        f.variableBindings.set(n, i), f = f.parent;
      }
    }
    hasVariable(e) {
      return this.variableBindings.has(e);
    }
    addBlockName(e, n, i, o, l, u = 0) {
      let { parser: f } = this, c = this.variableBindings.get(n);
      if (c && (c & 2) === 0) {
        if (i & 1)
          this.recordScopeError(147, o, l, n);
        else if (!(f.options.webcompat && (e & 1) === 0 && u & 2 && c === 64 && i === 64)) throw new D(o, l, 147, n);
      }
      if (this.type & 64 && this.parent?.hasVariable(n) && (this.parent.variableBindings.get(n) & 2) === 0)
        throw new D(o, l, 147, n);
      if (this.type & 512 && c && (c & 2) === 0 && i & 1 && this.recordScopeError(147, o, l, n), this.type & 32 && this.parent.variableBindings.get(n) & 768)
        throw new D(o, l, 161, n);
      this.variableBindings.set(n, i);
    }
    recordScopeError(e, n, i, ...o) {
      this.scopeError ?? (this.scopeError = {
        type: e,
        params: o,
        start: n,
        end: i
      });
    }
    reportScopeError() {
      let { scopeError: e } = this;
      if (e)
        throw new D(e.start, e.end, e.type, ...e.params);
    }
  };
  function At(t, e, n, i, o) {
    let l = t.createScope().createChildScope(512);
    return l.addBlockName(e, n, 1, i, o), l;
  }
  var ee = class {
    constructor(e, n = {}) {
      L(this, "source");
      L(this, "lastOnToken", null);
      L(this, "options");
      L(this, "token", 1048576);
      L(this, "flags", 0);
      L(this, "features", 0);
      L(this, "index", 0);
      L(this, "line", 1);
      L(this, "column", 0);
      L(this, "startIndex", 0);
      L(this, "end", 0);
      L(this, "tokenIndex", 0);
      L(this, "startColumn", 0);
      L(this, "tokenColumn", 0);
      L(this, "tokenLine", 1);
      L(this, "startLine", 1);
      L(this, "tokenValue", "");
      L(this, "tokenRaw", "");
      L(this, "tokenRegExp");
      L(this, "currentChar", 0);
      L(this, "exportedNames", /* @__PURE__ */ new Set());
      L(this, "exportedBindings", /* @__PURE__ */ new Set());
      L(this, "assignable", 0);
      L(this, "destructible", 0);
      L(this, "strictReservedRange", null);
      L(this, "firstAwaitLocation", null);
      L(this, "firstYieldLocation", null);
      L(this, "leadingDecorators", { decorators: [] });
      this.source = e, this.end = e.length, this.currentChar = e.charCodeAt(0), this.options = li(n), this.features = this.options.features, Array.isArray(this.options.onComment) && (this.options.onComment = ui(this.options.onComment, this.options)), Array.isArray(this.options.onToken) && (this.options.onToken = fi(this.options.onToken, this.options));
    }
    getToken() {
      return this.token;
    }
    setToken(e, n = !1) {
      this.token = e;
      let { onToken: i } = this.options;
      if (i)
        if (e !== 1048576) {
          let o = {
            start: {
              line: this.tokenLine,
              column: this.tokenColumn
            },
            end: {
              line: this.line,
              column: this.column
            }
          };
          !n && this.lastOnToken && i(...this.lastOnToken), this.lastOnToken = [qn(e), this.tokenIndex, this.index, o];
        } else
          this.lastOnToken && (i(...this.lastOnToken), this.lastOnToken = null);
      return e;
    }
    get tokenStart() {
      return {
        index: this.tokenIndex,
        line: this.tokenLine,
        column: this.tokenColumn
      };
    }
    get startPosition() {
      return {
        index: this.startIndex,
        line: this.startLine,
        column: this.startColumn
      };
    }
    get currentLocation() {
      return { index: this.index, line: this.line, column: this.column };
    }
    finishNode(e, n, i) {
      let { ranges: o } = this.options;
      if (o) {
        let l = i ? i.index : this.startIndex;
        o.start && (e.start = n.index), o.end && (e.end = l), o.range && (e.range = [n.index, l]);
      }
      return this.options.loc && (e.loc = {
        start: {
          line: n.line,
          column: n.column
        },
        end: i ? { line: i.line, column: i.column } : { line: this.startLine, column: this.startColumn }
      }, this.options.source && (e.loc.source = this.options.source)), e;
    }
    addBindingToExports(e) {
      this.exportedBindings.add(e);
    }
    declareUnboundVariable(e) {
      let { exportedNames: n } = this;
      n.has(e) && this.report(149, e), n.add(e);
    }
    report(e, ...n) {
      throw new D(this.tokenStart, this.currentLocation, e, ...n);
    }
    createScopeIfLexical(e, n) {
      if (this.options.lexical)
        return this.createScope(e, n);
    }
    createScope(e, n) {
      return new te(this, e, n);
    }
    createPrivateScopeIfLexical(e) {
      if (this.options.lexical)
        return new pt(this, e);
    }
    cloneIdentifier(e) {
      return structuredClone(e);
    }
    cloneStringLiteral(e) {
      return structuredClone(e);
    }
  };
  function ui(t, e) {
    return function(n, i, o, l, u) {
      let f = {
        type: n,
        value: i
      }, { ranges: c } = e;
      c && (c.start && (f.start = o), c.end && (f.end = l), c.range && (f.range = [o, l])), e.loc && (f.loc = u), t.push(f);
    };
  }
  function fi(t, e) {
    return function(n, i, o, l) {
      let u = {
        token: n
      }, { ranges: f } = e;
      f && (f.start && (u.start = i), f.end && (u.end = o), f.range && (u.range = [i, o])), e.loc && (u.loc = l), t.push(u);
    };
  }
  function ci(t, e = {}, n = 0) {
    let i = new ee(t, e);
    i.options.sourceType === "module" && (n |= 3), i.options.sourceType === "commonjs" && (n |= 69632), i.options.impliedStrict && (n |= 1), vn(i);
    let o = i.createScopeIfLexical(), l, u = "script";
    if (n & 2) {
      if (u = "module", l = gi(i, n | 8, o), o)
        for (let f of i.exportedBindings)
          o.hasVariable(f) || i.report(150, f);
    } else
      l = di(i, n | 8, o);
    return i.finishNode({
      type: "Program",
      sourceType: u,
      body: l
    }, { index: 0, line: 1, column: 0 }, i.currentLocation);
  }
  function di(t, e, n) {
    k(t, e | 32 | 262144);
    let i = [];
    for (; t.getToken() === 134283267; ) {
      let { index: o, tokenValue: l, tokenStart: u, tokenIndex: f } = t, c = t.getToken(), s = j(t, e);
      if (Ze(t, o, f, l)) {
        if (e |= 1, t.flags & 64)
          throw new D(t.tokenStart, t.currentLocation, 9);
        if (t.flags & 4096)
          throw new D(t.tokenStart, t.currentLocation, 15);
      }
      i.push(ke(t, e, s, c, u));
    }
    for (; t.getToken() !== 1048576; )
      i.push(It(t, e, n, void 0, {}, 4));
    return i;
  }
  function gi(t, e, n) {
    k(t, e | 32);
    let i = [];
    for (; t.getToken() === 134283267; ) {
      let { tokenStart: o } = t, l = t.getToken();
      i.push(ke(t, e, j(t, e), l, o));
    }
    for (; t.getToken() !== 1048576; )
      i.push(si(t, e, n));
    return i;
  }
  function si(t, e, n) {
    t.getToken() === 133 && Object.assign(t.leadingDecorators, {
      start: t.tokenStart,
      decorators: _t(t, e, void 0)
    });
    let i;
    switch (t.getToken()) {
      case 20564:
        i = Ri(t, e, n);
        break;
      case 86106:
        t.leadingDecorators.decorators.length && t.report(172), i = Fi(t, e, n);
        break;
      default:
        i = It(t, e, n, void 0, {}, 4);
    }
    return i;
  }
  function It(t, e, n, i, o, l = 2) {
    let u = t.tokenStart;
    switch (t.leadingDecorators.decorators.length && t.getToken() !== 86094 && t.report(172), t.getToken()) {
      case 86104:
        return nt(t, e, n, i, 1, 0, 0, u, l);
      case 133:
        t.features & 1 || t.report(30, "@");
      case 86094:
        return le(t, e, n, i, 0);
      case 86090:
        return St(t, e, n, i, 16);
      case 241737:
        return Di(t, e, n, i, o, l);
      case 209013:
        return Pi(t, e, n, i, o, l);
      case 209006:
        return (e & 2048 || e & 2 && e & 8) && Oi(t) ? Vi(t, e, n, i, o, l) : ht(t, e, n, i, o, 1, l);
      case 20564:
        t.report(103, "export");
      case 86106:
        switch (k(t, e), t.getToken()) {
          case 67174411:
            return nn(t, e, i, u);
          case 67108877:
            return en(t, e, u);
          default:
            t.report(103, "import");
        }
      case 209005:
        return pe(t, e, n, i, o, 1, 1, l);
      default:
        return ht(t, e, n, i, o, 1, l);
    }
  }
  function ht(t, e, n, i, o, l, u = 0) {
    switch (t.getToken()) {
      case 86088:
        return tn(t, e, n, i);
      case 20572:
        return mi(t, e, i);
      case 20569:
        return bi(t, e, n, i, o);
      case 20567:
        return Bi(t, e, n, i, o);
      case 20562:
        return Ni(t, e, n, i, o);
      case 20578:
        return wi(t, e, n, i, o);
      case 86110:
        return Ti(t, e, n, i, o);
      case 1074790417:
        return ki(t, e);
      case 2162700:
        return Ct(t, e, n?.createChildScope(), i, o, t.tokenStart);
      case 86112:
        return yi(t, e, i);
      case 20555:
        return Ei(t, e, o);
      case 20559:
        return ai(t, e, o);
      case 20577:
        return Ai(t, e, n, i, o);
      case 20579:
        return Ci(t, e, n, i, o);
      case 20560:
        return Si(t, e);
      case 209005:
        return pe(t, e, n, i, o, 0, l, u);
      case 20557:
        t.report(164);
      case 20566:
        t.report(165);
      case 86104:
        t.report(e & 1 ? 76 : t.options.webcompat ? 77 : 78);
      case 86094:
        t.report(79);
      default:
        return hi(t, e, n, i, o, l, u);
    }
  }
  function hi(t, e, n, i, o, l, u) {
    let { tokenValue: f, tokenStart: c } = t, s = t.getToken(), g;
    return s === 241737 ? (g = O(t, e), e & 1 && t.report(85), t.getToken() === 69271571 && t.report(84)) : g = _(t, e, i, 2, 0, 1, 0, 1, t.tokenStart, 1, 1), he(t, e, n, i, o, l, g, s, f, c, u);
  }
  function he(t, e, n, i, o, l, u, f, c, s, g) {
    if (f & 143360 && t.getToken() === 21)
      return me(t, e, n, i, o, c, u, f, l, s, g);
    let d = B(t, e, i, u, 0, 0, s);
    return d = M(t, e, i, 0, 0, s, d), t.getToken() === 18 && (d = r(t, e, i, 0, s, d)), ft(t, e, d, s);
  }
  function Ct(t, e, n, i, o, l = t.tokenStart, u = "BlockStatement") {
    let f = [];
    for (T(t, e | 32, 2162700); t.getToken() !== 1074790415; )
      f.push(It(t, e, n, i, { parent: o }));
    return T(t, e | 32, 1074790415), t.finishNode({
      type: u,
      body: f
    }, l);
  }
  function mi(t, e, n) {
    (e & 4096) === 0 && t.report(92);
    let i = t.tokenStart;
    k(t, e | 32);
    let o = t.flags & 1 || t.getToken() & 1048576 ? null : J(t, e, n, 0, 1, t.tokenStart);
    return X(t, e | 32), t.finishNode({
      type: "ReturnStatement",
      argument: o
    }, i);
  }
  function ft(t, e, n, i) {
    return X(t, e | 32), t.finishNode({
      type: "ExpressionStatement",
      expression: n
    }, i);
  }
  function me(t, e, n, i, o, l, u, f, c, s, g) {
    st(t, e, 0, f, 1), pn(t, o, l), k(t, e | 32);
    let d = c && (e & 1) === 0 && t.options.webcompat && t.getToken() === 86104 ? nt(t, e, n?.createChildScope(), i, 0, 0, 0, t.tokenStart, g) : ht(t, e, n, i, o, c, g);
    return t.finishNode({
      type: "LabeledStatement",
      label: u,
      body: d
    }, s);
  }
  function pe(t, e, n, i, o, l, u, f) {
    let { tokenValue: c, tokenStart: s } = t, g = t.getToken(), d = O(t, e);
    if (t.getToken() === 21)
      return me(t, e, n, i, o, c, d, g, u, s, f);
    let h = t.flags & 1;
    if (!h) {
      if (t.getToken() === 86104)
        return l || t.report(125), nt(t, e, n, i, 1, 0, 1, s, f);
      if (mt(e, t.getToken()))
        return d = dn(t, e, i, 1, s), t.getToken() === 18 && (d = r(t, e, i, 0, s, d)), ft(t, e, d, s);
    }
    return t.getToken() === 67174411 ? d = ae(t, e, i, d, 1, 1, h, s) : t.getToken() === 10 ? (Jt(t, e, g), (g & 36864) === 36864 && (t.flags |= 256), d = Lt(t, e | 2048, i, t.tokenValue, d, 0, 1, 0, s)) : t.assignable = 1, d = B(t, e, i, d, 0, 0, s), d = M(t, e, i, 0, 0, s, d), t.assignable = 1, t.getToken() === 18 && (d = r(t, e, i, 0, s, d)), ft(t, e, d, s);
  }
  function ke(t, e, n, i, o) {
    let l = t.startIndex;
    i !== 1074790417 && (t.assignable = 2, n = B(t, e, void 0, n, 0, 0, o), t.getToken() !== 1074790417 && (n = M(t, e, void 0, 0, 0, o, n), t.getToken() === 18 && (n = r(t, e, void 0, 0, o, n))), X(t, e | 32));
    let u = {
      type: "ExpressionStatement",
      expression: n
    };
    return n.type === "Literal" && typeof n.value == "string" && (u.directive = t.source.slice(o.index + 1, l - 1)), t.finishNode(u, o);
  }
  function ki(t, e) {
    let n = t.tokenStart;
    return k(t, e | 32), t.finishNode({
      type: "EmptyStatement"
    }, n);
  }
  function yi(t, e, n) {
    let i = t.tokenStart;
    k(t, e | 32), t.flags & 1 && t.report(90);
    let o = J(t, e, n, 0, 1, t.tokenStart);
    return X(t, e | 32), t.finishNode({
      type: "ThrowStatement",
      argument: o
    }, i);
  }
  function bi(t, e, n, i, o) {
    let l = t.tokenStart;
    k(t, e), T(t, e | 32, 67174411), t.assignable = 1;
    let u = J(t, e, i, 0, 1, t.tokenStart);
    T(t, e | 32, 16);
    let f = Re(t, e, n, i, o), c = null;
    return t.getToken() === 20563 && (k(t, e | 32), c = Re(t, e, n, i, o)), t.finishNode({
      type: "IfStatement",
      test: u,
      consequent: f,
      alternate: c
    }, l);
  }
  function Re(t, e, n, i, o) {
    let { tokenStart: l } = t;
    return e & 1 || !t.options.webcompat || t.getToken() !== 86104 ? ht(t, e, n, i, { parent: o }, 0) : nt(t, e, n?.createChildScope(), i, 0, 0, 0, l);
  }
  function Ti(t, e, n, i, o) {
    let l = t.tokenStart;
    k(t, e), T(t, e | 32, 67174411);
    let u = J(t, e, i, 0, 1, t.tokenStart);
    T(t, e, 16), T(t, e, 2162700);
    let f = [], c = 0;
    for (n = n?.createChildScope(8); t.getToken() !== 1074790415; ) {
      let { tokenStart: s } = t, g = null, d = [];
      for (N(t, e | 32, 20556) ? g = J(t, e, i, 0, 1, t.tokenStart) : (T(t, e | 32, 20561), c && t.report(89), c = 1), T(t, e | 32, 21); t.getToken() !== 20556 && t.getToken() !== 1074790415 && t.getToken() !== 20561; ) {
        let h = It(t, e | 4, n, i, {
          parent: o
        });
        h.type === "VariableDeclaration" && (h.kind === "using" || h.kind === "await using") && t.report(30, h.kind), d.push(h);
      }
      f.push(t.finishNode({
        type: "SwitchCase",
        test: g,
        consequent: d
      }, s));
    }
    return T(t, e | 32, 1074790415), t.finishNode({
      type: "SwitchStatement",
      discriminant: u,
      cases: f
    }, l);
  }
  function wi(t, e, n, i, o) {
    let l = t.tokenStart;
    k(t, e), T(t, e | 32, 67174411);
    let u = J(t, e, i, 0, 1, t.tokenStart);
    T(t, e | 32, 16);
    let f = Et(t, e, n, i, o);
    return t.finishNode({
      type: "WhileStatement",
      test: u,
      body: f
    }, l);
  }
  function Et(t, e, n, i, o) {
    return ht(t, (e | 131072) ^ 131072 | 128, n, i, { loop: 1, parent: o }, 0);
  }
  function ai(t, e, n) {
    (e & 128) === 0 && t.report(68);
    let i = t.tokenStart;
    k(t, e);
    let o = null;
    if ((t.flags & 1) === 0 && t.getToken() & 143360) {
      let { tokenValue: l } = t;
      re(t, n, l, 1) || t.report(140, l), o = O(t, e | 32);
    }
    return X(t, e | 32), t.finishNode({
      type: "ContinueStatement",
      label: o
    }, i);
  }
  function Ei(t, e, n) {
    let i = t.tokenStart;
    k(t, e | 32);
    let o = null;
    if ((t.flags & 1) === 0 && t.getToken() & 143360) {
      let { tokenValue: l } = t;
      re(t, n, l, 0) || t.report(140, l), o = O(t, e | 32);
    } else (e & 132) === 0 && t.report(69);
    return X(t, e | 32), t.finishNode({
      type: "BreakStatement",
      label: o
    }, i);
  }
  function Ci(t, e, n, i, o) {
    let l = t.tokenStart;
    k(t, e), e & 1 && t.report(91), T(t, e | 32, 67174411);
    let u = J(t, e, i, 0, 1, t.tokenStart);
    T(t, e | 32, 16);
    let f = ht(t, e, n, i, o, 0, 2);
    return t.finishNode({
      type: "WithStatement",
      object: u,
      body: f
    }, l);
  }
  function Si(t, e) {
    let n = t.tokenStart;
    return k(t, e | 32), X(t, e | 32), t.finishNode({
      type: "DebuggerStatement"
    }, n);
  }
  function Ai(t, e, n, i, o) {
    let l = t.tokenStart;
    k(t, e | 32);
    let u = n?.createChildScope(16), f = Ct(t, e, u, i, { parent: o }), { tokenStart: c } = t, s = N(t, e | 32, 20557) ? Ii(t, e, n, i, o, c) : null, g = null;
    if (t.getToken() === 20566) {
      k(t, e | 32);
      let d = n?.createChildScope(4);
      g = Ct(t, e, d, i, { parent: o });
    }
    return !s && !g && t.report(88), t.finishNode({
      type: "TryStatement",
      block: f,
      handler: s,
      finalizer: g
    }, l);
  }
  function Ii(t, e, n, i, o, l) {
    let u = null;
    N(t, e, 67174411) && (n = n?.createChildScope(4), u = hn(t, e, n, i, (t.getToken() & 2097152) === 2097152 ? 256 : 512), t.getToken() === 18 ? t.report(86) : t.getToken() === 1077936155 && t.report(87), T(t, e | 32, 16));
    let f = n?.createChildScope(32), c = Ct(t, e, f, i, { parent: o });
    return t.finishNode({
      type: "CatchClause",
      param: u,
      body: c
    }, l);
  }
  function Li(t, e, n, i, o) {
    n = n?.createChildScope();
    let l = 38532;
    return e = (e | l) ^ l | 256 | 2048 | 524288 | 65536, Ct(t, e, n, i, {}, o, "StaticBlock");
  }
  function Ni(t, e, n, i, o) {
    let l = t.tokenStart;
    k(t, e | 32);
    let u = Et(t, e, n, i, o);
    T(t, e, 20578), T(t, e | 32, 67174411);
    let f = J(t, e, i, 0, 1, t.tokenStart);
    return T(t, e | 32, 16), N(t, e | 32, 1074790417), t.finishNode({
      type: "DoWhileStatement",
      body: u,
      test: f
    }, l);
  }
  function Di(t, e, n, i, o, l) {
    let { tokenValue: u, tokenStart: f, currentLocation: c } = t, s = t.getToken(), g = O(t, e);
    if (t.getToken() & 2240512 && (t.getToken() & 20480) !== 20480) {
      let d = tt(t, e, n, i, 8);
      return X(t, e | 32), t.finishNode({
        type: "VariableDeclaration",
        kind: "let",
        declarations: d
      }, f);
    }
    if (t.assignable = 1, e & 1 && t.report(85), t.getToken() === 21)
      return me(t, e, n, i, o, u, g, s, 1, f, l);
    if (t.getToken() === 10) {
      let d;
      t.options.lexical && (d = At(t, e, u, f, c)), t.flags = (t.flags | 128) ^ 128, g = bt(t, e, d, i, [g], 0, f);
    } else
      g = B(t, e, i, g, 0, 0, f), g = M(t, e, i, 0, 0, f, g);
    return t.getToken() === 18 && (g = r(t, e, i, 0, f, g)), ft(t, e, g, f);
  }
  function Oi(t) {
    let { index: e, source: n } = t, i = e;
    for (; i < t.end; ) {
      let l = n.charCodeAt(i);
      if (l === 10 || l === 13 || l === 8232 || l === 8233)
        return !1;
      if (/\s/u.test(n[i])) {
        i++;
        continue;
      }
      if (l === 47 && n.charCodeAt(i + 1) === 42) {
        for (i += 2; i < t.end; ) {
          let u = n.charCodeAt(i);
          if (u === 10 || u === 13 || u === 8232 || u === 8233)
            return !1;
          if (u === 42 && n.charCodeAt(i + 1) === 47) {
            i += 2;
            break;
          }
          i++;
        }
        continue;
      }
      break;
    }
    if (n.slice(i, i + 5) !== "using")
      return !1;
    let o = n.codePointAt(i + 5);
    return o === void 0 || o !== 92 && !wt(o);
  }
  function jt(t) {
    return (t & 143360) === 143360 && (t & 20480) !== 20480;
  }
  function Pi(t, e, n, i, o, l) {
    let { tokenStart: u, tokenValue: f, currentLocation: c } = t, s = t.getToken(), g = O(t, e);
    if ((t.flags & 1) === 0 && jt(t.getToken()))
      return l & 4 && e & 8 && (e & 2) === 0 && (e & 4096) === 0 && t.report(30, P[t.getToken() & 255]), St(t, e, n, i, 16, l, "using", u, 1);
    if (t.assignable = 1, t.getToken() === 10) {
      let d;
      t.options.lexical && (d = At(t, e, f, u, c)), t.flags = (t.flags | 128) ^ 128;
      let h = bt(t, e, d, i, [g], 0, u);
      return ft(t, e, h, u);
    }
    return he(t, e, n, i, o, 1, g, s, f, u, l);
  }
  function Vi(t, e, n, i, o, l) {
    let u = t.tokenStart;
    e & 524288 && t.report(179), k(t, e | 32);
    let f;
    if ((t.flags & 1) === 0 && t.getToken() === 209013) {
      let s = t.tokenStart, g = O(t, e);
      if ((t.flags & 1) === 0 && jt(t.getToken()))
        return St(t, e, n, i, 16, l, "await using", u, 1);
      f = B(t, e, i, g, 0, 0, s);
    } else
      f = v(t, e, i, 0, 0, 1);
    t.getToken() === 8391735 && t.report(33), t.assignable = 2;
    let c = t.finishNode({
      type: "AwaitExpression",
      argument: f
    }, u);
    return he(t, e, n, i, o, 0, c, 1048576, "", u, l);
  }
  function St(t, e, n, i, o, l = 0, u, f = t.tokenStart, c = 0) {
    let s = f;
    c || k(t, e);
    let g = tt(t, e, n, i, o, l, u);
    return X(t, e | 32), t.finishNode({
      type: "VariableDeclaration",
      kind: u ?? (o & 8 ? "let" : "const"),
      declarations: g
    }, s);
  }
  function tn(t, e, n, i, o = 0) {
    let l = t.tokenStart;
    k(t, e);
    let u = tt(t, e, n, i, 4, o);
    return X(t, e | 32), t.finishNode({
      type: "VariableDeclaration",
      kind: "var",
      declarations: u
    }, l);
  }
  function tt(t, e, n, i, o, l = 0, u) {
    let f = 1, c = ne(t, e, n, i, o, l, u), s = [c], g = u && t.options.lexical ? /* @__PURE__ */ new Set([c.id.name]) : void 0;
    for (; N(t, e, 18); ) {
      f++;
      let d = ne(t, e, n, i, o, l, u);
      if (g) {
        let { name: h } = d.id;
        g.has(h) && t.report(147, h), g.add(h);
      }
      s.push(d);
    }
    return f > 1 && l & 32 && t.getToken() & 262144 && t.report(61, P[t.getToken() & 255]), s;
  }
  function ne(t, e, n, i, o, l, u) {
    let { tokenStart: f } = t, c = t.getToken(), s = null;
    u && (c & 2097152) === 2097152 && t.report(50);
    let g = hn(t, e, n, i, o, l);
    if (t.getToken() === 1077936155) {
      if (k(t, e | 32), s = F(t, e, i, 1, 0, t.tokenStart, l), l & 32 && (t.getToken() === 471156 || t.getToken() === 8673330 && (c & 2097152 || (o & 4) === 0 || e & 1 || !t.options.webcompat)))
        throw new D(f, t.currentLocation, 60, t.getToken() === 471156 ? "of" : "in");
    } else (o & 16 || (c & 2097152) > 0) && (t.getToken() & 262144) !== 262144 && t.report(59, u ?? (o & 16 ? "const" : "destructuring"));
    return t.finishNode({
      type: "VariableDeclarator",
      id: g,
      init: s
    }, f);
  }
  function Bi(t, e, n, i, o) {
    let l = t.tokenStart;
    k(t, e), e & 524288 && t.getToken() === 209006 && t.report(179);
    let u = ((e & 2048) > 0 || (e & 2) > 0 && (e & 8) > 0) && N(t, e, 209006);
    T(t, e | 32, 67174411), n = n?.createChildScope(1);
    let f = null, c = null, s = 0, g = null, d = t.getToken() === 86088 || t.getToken() === 241737 || t.getToken() === 86090 || t.getToken() === 209013, h, y = !1, w, { tokenStart: a } = t, A = t.getToken();
    if (d)
      if (A === 241737)
        g = O(t, e), t.getToken() & 2240512 && (t.getToken() & 20480) !== 20480 ? (g = t.finishNode({
          type: "VariableDeclaration",
          kind: "let",
          declarations: tt(t, e | 131072, n, i, 8, 32)
        }, a), t.assignable = 1) : e & 1 ? t.report(67) : (d = !1, t.assignable = 1, g = B(t, e, i, g, 0, 0, a), t.getToken() === 471156 && t.report(117));
      else if (A === 209013) {
        let C = O(t, e);
        if ((t.flags & 1) !== 0 || !jt(t.getToken()))
          d = !1, t.assignable = 1, g = B(t, e, i, C, 0, 0, a);
        else if (t.getToken() === 471156) {
          let I = t.tokenStart, b = t.currentLocation, S = t.getToken(), Q = t.tokenValue, it = O(t, e);
          if (t.getToken() !== 1077936155 && t.getToken() !== 8673330 && t.getToken() !== 1074790417 && t.getToken() !== 18)
            d = !1, y = !0, t.assignable = 1, g = C;
          else {
            h = "using", st(t, e, 16, S, 0), n?.addBlockName(e, Q, 16, I, b, 32);
            let G = null;
            if (t.getToken() === 1077936155) {
              if (k(t, e | 32), G = F(t, e | 131072, i, 1, 0, t.tokenStart), (t.getToken() & 262144) === 262144)
                throw new D(I, t.currentLocation, 60, t.getToken() === 471156 ? "of" : "in");
            } else t.getToken() !== 8673330 && t.report(59, h);
            let U = [
              t.finishNode({
                type: "VariableDeclarator",
                id: it,
                init: G
              }, I)
            ], Kt = t.options.lexical ? /* @__PURE__ */ new Set([Q]) : void 0;
            for (; N(t, e | 131072, 18); ) {
              let Ae = ne(t, e | 131072, n, i, 16, 32, h);
              if (Kt) {
                let { name: Zt } = Ae.id;
                Kt.has(Zt) && t.report(147, Zt), Kt.add(Zt);
              }
              U.push(Ae);
            }
            U.length > 1 && t.getToken() & 262144 && t.report(61, P[t.getToken() & 255]), g = t.finishNode({
              type: "VariableDeclaration",
              kind: h,
              declarations: U
            }, a), t.assignable = 1;
          }
        } else
          h = "using", g = t.finishNode({
            type: "VariableDeclaration",
            kind: h,
            declarations: tt(t, e | 131072, n, i, 16, 32, h)
          }, a), t.assignable = 1;
      } else
        k(t, e), g = t.finishNode(A === 86088 ? {
          type: "VariableDeclaration",
          kind: "var",
          declarations: tt(t, e | 131072, n, i, 4, 32)
        } : {
          type: "VariableDeclaration",
          kind: "const",
          declarations: tt(t, e | 131072, n, i, 16, 32)
        }, a), t.assignable = 1;
    else if (A === 209006 && (e & 2048 || e & 2 && e & 8)) {
      e & 524288 && t.report(179), k(t, e | 32);
      let C;
      if ((t.flags & 1) === 0 && t.getToken() === 209013) {
        let I = t.tokenStart, b = O(t, e);
        (t.flags & 1) === 0 && jt(t.getToken()) ? (h = "await using", d = !0, g = t.finishNode({
          type: "VariableDeclaration",
          kind: h,
          declarations: tt(t, e | 131072, n, i, 16, 32, h)
        }, a), t.assignable = 1) : C = B(t, e, i, b, 0, 0, I);
      } else
        C = v(t, e, i, 0, 0, 1);
      d || (t.getToken() === 8391735 && t.report(33), t.assignable = 2, g = t.finishNode({
        type: "AwaitExpression",
        argument: C
      }, a));
    } else if (u && A === 209005) {
      let C = O(t, e);
      t.assignable = 1, g = B(t, e | 131072, i, C, 0, 0, a);
    } else if (A === 1074790417)
      u && t.report(82);
    else if ((A & 2097152) === 2097152) {
      let C = t.tokenStart;
      g = A === 2162700 ? Y(t, e, void 0, i, 1, 0, 0, 2, 32) : $(t, e, void 0, i, 1, 0, 0, 2, 32), s = t.destructible, s & 64 && t.report(63), t.assignable = s & 16 ? 2 : 1, g = B(t, e | 131072, i, g, 0, 0, C);
    } else
      g = v(t, e | 131072, i, 1, 0, 1);
    if (y || (t.getToken() & 262144) === 262144) {
      if (y || t.getToken() === 471156) {
        t.assignable & 2 && t.report(80, u ? "await" : "of"), Z(t, g), y || k(t, e | 32), w = F(t, e, i, 1, 0, t.tokenStart), T(t, e | 32, 16);
        let I = Et(t, e, n, i, o);
        return t.finishNode({
          type: "ForOfStatement",
          left: g,
          right: w,
          body: I,
          await: u
        }, l);
      }
      h && t.report(30, "in"), t.assignable & 2 && t.report(80, "in"), Z(t, g), k(t, e | 32), u && t.report(82), w = J(t, e, i, 0, 1, t.tokenStart), T(t, e | 32, 16);
      let C = Et(t, e, n, i, o);
      return t.finishNode({
        type: "ForInStatement",
        body: C,
        left: g,
        right: w
      }, l);
    }
    u && t.report(82), d || (s & 8 && t.getToken() !== 1077936155 && t.report(80, "loop"), g = M(t, e | 131072, i, 0, 0, a, g)), t.getToken() === 18 && (g = r(t, e, i, 0, a, g)), T(t, e | 32, 1074790417), t.getToken() !== 1074790417 && (f = J(t, e, i, 0, 1, t.tokenStart)), T(t, e | 32, 1074790417), t.getToken() !== 16 && (c = J(t, e, i, 0, 1, t.tokenStart)), T(t, e | 32, 16);
    let E = Et(t, e, n, i, o);
    return t.finishNode({
      type: "ForStatement",
      init: g,
      test: f,
      update: c,
      body: E
    }, l);
  }
  function ie(t, e, n) {
    return mt(e, t.getToken()) || t.report(120), (t.getToken() & 537079808) === 537079808 && t.report(121), n?.addBlockName(e, t.tokenValue, 8, t.tokenStart, t.currentLocation), O(t, e);
  }
  function Fi(t, e, n) {
    let i = t.tokenStart;
    k(t, e);
    let o, l = !1, u = null, { tokenStart: f } = t, c = [];
    if (t.getToken() === 134283267)
      o = j(t, e);
    else {
      if (t.getToken() & 143360) {
        let d = t.getToken(), { tokenValue: h, tokenStart: y, currentLocation: w } = t, a = t.features & 2 && (d & -2147483648) === 0 && h == "defer", A = t.features & 4 && (d & -2147483648) === 0 && h == "source";
        if (a || A) {
          let E = O(t, e);
          if (h === "defer")
            t.getToken() === 8391476 ? (u = "defer", c = [rt(t, e, n)]) : t.getToken() === 209011 || t.getToken() === 18 ? (n?.addBlockName(e, h, 8, y, w), c = [
              t.finishNode({
                type: "ImportDefaultSpecifier",
                local: E
              }, f)
            ]) : t.report(108);
          else if (t.getToken() === 209011) {
            let C = t.getToken(), I = t.tokenStart, b = t.currentLocation, S = O(t, e);
            t.getToken() === 209011 ? (st(t, e, 16, C, 0), n?.addBlockName(e, S.name, 8, I, b), u = "source", c = [
              t.finishNode({
                type: "ImportDefaultSpecifier",
                local: S
              }, I)
            ]) : (n?.addBlockName(e, h, 8, y, w), c = [
              t.finishNode({
                type: "ImportDefaultSpecifier",
                local: E
              }, f)
            ], t.getToken() !== 134283267 && t.report(105, "Import"), o = j(t, e), l = !0);
          } else if (t.getToken() & 143360) {
            u = "source";
            let C = t.tokenStart, I = ie(t, e, n);
            c = [
              t.finishNode({
                type: "ImportDefaultSpecifier",
                local: I
              }, C)
            ];
          } else t.getToken() === 18 ? (n?.addBlockName(e, h, 8, y, w), c = [
            t.finishNode({
              type: "ImportDefaultSpecifier",
              local: E
            }, f)
          ]) : t.report(109);
        } else {
          let E = ie(t, e, n);
          c = [
            t.finishNode({
              type: "ImportDefaultSpecifier",
              local: E
            }, f)
          ];
        }
        if (u === null && !l && N(t, e, 18))
          switch (t.getToken()) {
            case 8391476:
              c.push(rt(t, e, n));
              break;
            case 2162700:
              je(t, e, n, c);
              break;
            default:
              t.report(107);
          }
      } else
        switch (t.getToken()) {
          case 8391476:
            c = [rt(t, e, n)];
            break;
          case 2162700:
            je(t, e, n, c);
            break;
          case 67174411:
            return nn(t, e, void 0, i);
          case 67108877:
            return en(t, e, i);
          default:
            t.report(30, P[t.getToken() & 255]);
        }
      l || (o = Mi(t, e));
    }
    let s = oe(t, e), g = {
      type: "ImportDeclaration",
      specifiers: c,
      source: o,
      attributes: s,
      ...t.features & 2 || t.features & 4 ? { phase: u } : null
    };
    return X(t, e | 32), t.finishNode(g, i);
  }
  function rt(t, e, n) {
    let { tokenStart: i } = t;
    if (k(t, e), T(t, e, 77932), (t.getToken() & 134217728) === 134217728)
      throw new D(i, t.currentLocation, 30, P[t.getToken() & 255]);
    return t.finishNode({
      type: "ImportNamespaceSpecifier",
      local: ie(t, e, n)
    }, i);
  }
  function Mi(t, e) {
    return T(t, e, 209011), t.getToken() !== 134283267 && t.report(105, "Import"), j(t, e);
  }
  function je(t, e, n, i) {
    for (k(t, e); t.getToken() & 143360 || t.getToken() === 134283267; ) {
      let { tokenValue: o, tokenStart: l, currentLocation: u } = t, f = l, c = t.getToken(), s = Bt(t, e), g;
      N(t, e, 77932) ? ((t.getToken() & 134217728) === 134217728 || t.getToken() === 18 ? t.report(106) : st(t, e, 16, t.getToken(), 0), o = t.tokenValue, l = t.tokenStart, u = t.currentLocation, g = O(t, e)) : s.type === "Identifier" ? (st(t, e, 16, c, 0), g = t.cloneIdentifier(s)) : t.report(25, P[108]), n?.addBlockName(e, o, 8, l, u), i.push(t.finishNode({
        type: "ImportSpecifier",
        local: g,
        imported: s
      }, f)), t.getToken() !== 1074790415 && T(t, e, 18);
    }
    return T(t, e, 1074790415), i;
  }
  function en(t, e, n) {
    let i = on(t, e, t.finishNode({
      type: "Identifier",
      name: "import"
    }, n), n);
    return i = B(t, e, void 0, i, 0, 0, n), i = M(t, e, void 0, 0, 0, n, i), t.getToken() === 18 && (i = r(t, e, void 0, 0, n, i)), ft(t, e, i, n);
  }
  function nn(t, e, n, i) {
    let o = ye(t, e, n, 0, i);
    return t.assignable = 2, o = B(t, e, n, o, 0, 0, i), o = M(t, e, n, 0, 0, i, o), t.getToken() === 18 && (o = r(t, e, n, 0, i, o)), ft(t, e, o, i);
  }
  function Ri(t, e, n) {
    let i = t.leadingDecorators.decorators.length ? t.leadingDecorators.start : t.tokenStart;
    k(t, e | 32);
    let o = N(t, e | 32, 20561);
    t.leadingDecorators.decorators.length && t.getToken() !== 86094 && t.report(172);
    let l = [], u = null, f = null, c = [];
    if (o) {
      switch (t.getToken()) {
        case 86104: {
          u = nt(t, e, n, void 0, 1, 1, 0, t.tokenStart, 4);
          break;
        }
        case 133:
          t.features & 1 || t.report(30, "@");
        case 86094:
          u = le(t, e, n, void 0, 1);
          break;
        case 209005: {
          let { tokenStart: g } = t;
          u = O(t, e);
          let { flags: d } = t;
          if ((d & 1) === 0 && t.getToken() === 86104) {
            u = nt(t, e, n, void 0, 1, 1, 1, g, 4);
            break;
          }
          t.getToken() === 10 ? u = Lt(t, e & -9, void 0, "async", u, 0, 1, 0, g) : (d & 1) === 0 && t.getToken() === 67174411 ? (u = ae(t, e, void 0, u, 1, 1, d, g), u = B(t, e, void 0, u, 0, 0, g), u = M(t, e, void 0, 0, 0, g, u)) : (d & 1) === 0 && t.getToken() & 143360 ? (n && (n = At(t, e, t.tokenValue, t.tokenStart, t.currentLocation)), u = O(t, e), u = bt(t, e, n, void 0, [u], 1, g)) : (u = B(t, e, void 0, u, 0, 0, g), u = M(t, e, void 0, 0, 0, g, u)), X(t, e | 32);
          break;
        }
        default:
          u = F(t, e, void 0, 1, 0, t.tokenStart), X(t, e | 32);
      }
      return n && t.declareUnboundVariable("default"), t.finishNode({
        type: "ExportDefaultDeclaration",
        declaration: u
      }, i);
    }
    switch (t.getToken()) {
      case 8391476: {
        k(t, e);
        let g = null;
        N(t, e, 77932) && (n && t.declareUnboundVariable(t.tokenValue), g = Bt(t, e)), T(t, e, 209011), t.getToken() !== 134283267 && t.report(105, "Export"), f = j(t, e);
        let h = oe(t, e), y = {
          type: "ExportAllDeclaration",
          source: f,
          exported: g,
          attributes: h
        };
        return X(t, e | 32), t.finishNode(y, i);
      }
      case 2162700: {
        k(t, e);
        let g = [], d = [], h = 0;
        for (; t.getToken() & 143360 || t.getToken() === 134283267; ) {
          let { tokenStart: y, tokenValue: w } = t, a = Bt(t, e);
          a.type === "Literal" && (h = 1);
          let A;
          t.getToken() === 77932 ? (k(t, e), (t.getToken() & 143360) === 0 && t.getToken() !== 134283267 && t.report(106), n && (g.push(t.tokenValue), d.push(w)), A = Bt(t, e)) : (n && (g.push(t.tokenValue), d.push(t.tokenValue)), A = a.type === "Literal" ? t.cloneStringLiteral(a) : t.cloneIdentifier(a)), l.push(t.finishNode({
            type: "ExportSpecifier",
            local: a,
            exported: A
          }, y)), t.getToken() !== 1074790415 && T(t, e, 18);
        }
        T(t, e, 1074790415), N(t, e, 209011) ? (t.getToken() !== 134283267 && t.report(105, "Export"), f = j(t, e), c = oe(t, e), n && g.forEach((y) => t.declareUnboundVariable(y))) : (h && t.report(174), n && (g.forEach((y) => t.declareUnboundVariable(y)), d.forEach((y) => t.addBindingToExports(y)))), X(t, e | 32);
        break;
      }
      case 133:
        t.features & 1 || t.report(30, "@");
      case 86094:
        u = le(t, e, n, void 0, 2);
        break;
      case 86104:
        u = nt(t, e, n, void 0, 1, 2, 0, t.tokenStart, 4);
        break;
      case 241737:
        u = St(t, e, n, void 0, 8, 64);
        break;
      case 86090:
        u = St(t, e, n, void 0, 16, 64);
        break;
      case 86088:
        u = tn(t, e, n, void 0, 64);
        break;
      case 209005: {
        let { tokenStart: g } = t;
        if (k(t, e), (t.flags & 1) === 0 && t.getToken() === 86104) {
          u = nt(t, e, n, void 0, 1, 2, 1, g, 4);
          break;
        }
      }
      default:
        t.report(30, P[t.getToken() & 255]);
    }
    let s = {
      type: "ExportNamedDeclaration",
      declaration: u,
      specifiers: l,
      source: f,
      attributes: c
    };
    return t.finishNode(s, i);
  }
  function F(t, e, n, i, o, l, u = 0) {
    let f = _(t, e, n, 2, 0, i, o, 1, l, u, e & 131072 ? 0 : 1);
    return f = B(t, e, n, f, o, 0, l), M(t, e, n, o, 0, l, f);
  }
  function r(t, e, n, i, o, l) {
    let u = [l];
    for (; N(t, e | 32, 18); )
      u.push(F(t, e, n, 1, i, t.tokenStart));
    return t.finishNode({
      type: "SequenceExpression",
      expressions: u
    }, o);
  }
  function J(t, e, n, i, o, l) {
    let u = F(t, e, n, o, i, l);
    return t.getToken() === 18 ? r(t, e, n, i, l, u) : u;
  }
  function M(t, e, n, i, o, l, u) {
    let f = t.getToken();
    if ((f & 4194304) === 4194304) {
      t.assignable & 2 && t.report(26), (f & 524288) === 524288 && t.assignable & 4 && t.report(26), (!o && f === 1077936155 && u.type === "ArrayExpression" || u.type === "ObjectExpression") && Z(t, u), k(t, e | 32);
      let c = F(t, e, n, 1, i, t.tokenStart);
      return t.assignable = 2, t.finishNode(o ? {
        type: "AssignmentPattern",
        left: u,
        right: c
      } : {
        type: "AssignmentExpression",
        left: u,
        operator: P[f & 255],
        right: c
      }, l);
    }
    return (f & 8388608) === 8388608 && (u = et(t, e, n, i, l, 4, f, u)), N(t, e | 32, 22) && (u = lt(t, e, n, u, l)), u;
  }
  function Vt(t, e, n, i, o, l, u) {
    let f = t.getToken();
    k(t, e | 32);
    let c = F(t, e, n, 1, i, t.tokenStart);
    return u = t.finishNode(o ? {
      type: "AssignmentPattern",
      left: u,
      right: c
    } : {
      type: "AssignmentExpression",
      left: u,
      operator: P[f & 255],
      right: c
    }, l), t.assignable = 2, u;
  }
  function lt(t, e, n, i, o) {
    let l = F(t, (e | 131072) ^ 131072, n, 1, 0, t.tokenStart);
    T(t, e | 32, 21), t.assignable = 1;
    let u = F(t, e, n, 1, 0, t.tokenStart);
    return t.assignable = 2, t.finishNode({
      type: "ConditionalExpression",
      test: i,
      consequent: l,
      alternate: u
    }, o);
  }
  function et(t, e, n, i, o, l, u, f) {
    if ((t.flags & 16384) === 16384)
      return t.flags = (t.flags | 16384) ^ 16384, f;
    let c = -((e & 131072) > 0) & 8673330, s, g;
    for (t.assignable = 2; t.getToken() & 8388608 && (s = t.getToken(), g = s & 3840, (s & 524288 && u & 268435456 || u & 524288 && s & 268435456) && t.report(167), !(g + ((s === 8391735) << 8) - ((c === s) << 12) <= l)); )
      k(t, e | 32), f = t.finishNode({
        type: s & 524288 || s & 268435456 ? "LogicalExpression" : "BinaryExpression",
        left: f,
        right: et(t, e, n, i, t.tokenStart, g, s, v(t, e, n, 0, i, 1, (e & 131072) === 0 && 2048 > g ? 1 : 0)),
        operator: P[s & 255]
      }, o);
    return t.getToken() === 1077936155 && t.report(26), f;
  }
  function ji(t, e, n, i, o) {
    i || t.report(0);
    let { tokenStart: l } = t, u = t.getToken();
    k(t, e | 32);
    let f = v(t, e, n, 0, o, 1);
    return t.getToken() === 8391735 && t.report(33), e & 1 && u === 16863276 && (f.type === "Identifier" ? t.report(123) : xn(f) && t.report(129)), t.assignable = 2, t.finishNode({
      type: "UnaryExpression",
      operator: P[u & 255],
      argument: f,
      prefix: !0
    }, l);
  }
  function Ui(t, e, n, i, o, l, u, f) {
    let c = t.getToken(), s = O(t, e), { flags: g } = t;
    if ((g & 1) === 0) {
      if (t.getToken() === 86104)
        return un(t, e, n, 1, i, f);
      if (mt(e, t.getToken()))
        return o || t.report(0), (t.getToken() & 36864) === 36864 && (t.flags |= 256), dn(t, e, n, l, f);
    }
    return !u && t.getToken() === 67174411 ? ae(t, e, n, s, l, 1, g, f) : t.getToken() === 10 ? (Jt(t, e, c), u && t.report(51), (c & 36864) === 36864 && (t.flags |= 256), Lt(t, e, n, t.tokenValue, s, u, l, 0, f)) : (t.assignable = 1, s);
  }
  function Xi(t, e, n, i, o, l) {
    if (i && ((t.destructible & 256) === 0 && (t.firstYieldLocation ?? (t.firstYieldLocation = { start: l, end: t.currentLocation })), t.destructible |= 256), e & 1024) {
      if (k(t, e | 32), e & 8192)
        throw new D(l, t.startPosition, 32);
      o || t.report(26), t.getToken() === 22 && t.report(126);
      let u = null, f = !1;
      return (t.flags & 1) === 0 ? (f = N(t, e | 32, 8391476), (t.getToken() & 77824 || f) && (u = F(t, e, n, 1, 0, t.tokenStart))) : t.getToken() === 8391476 && t.report(30, P[t.getToken() & 255]), t.getToken() & 75497472 && (u === null && (t.flags & 1) === 0 && t.report(30, P[t.getToken() & 255]), t.flags |= 16384), t.assignable = 2, t.finishNode({
        type: "YieldExpression",
        argument: u,
        delegate: f
      }, l);
    }
    return e & 1 && t.report(97, "yield"), we(t, e, n, 0, o);
  }
  function Ji(t, e, n, i, o, l, u) {
    o && ((t.destructible & 128) === 0 && (t.firstAwaitLocation ?? (t.firstAwaitLocation = { start: u, end: t.currentLocation })), t.destructible |= 128), e & 524288 && t.report(179);
    let f = (t.getToken() & -2147483648) !== 0, c = !f && e & 2050 ? 1 : 0, s = we(t, e, n, c, l);
    if (f || s.type === "ArrowFunctionExpression" || (t.getToken() & 65536) === 0 && (t.getToken() & 36864) !== 36864) {
      if (e & 2048)
        throw new D(u, t.startPosition, 178);
      if (e & 2)
        throw new D(u, t.startPosition, 112);
      if (e & 8192 && e & 2048)
        throw new D(u, t.startPosition, 112);
      return s;
    }
    if (e & 8192 && (e & 2050 || t.getToken() & 143360))
      throw new D(u, t.startPosition, 31);
    if (e & 2048 || e & 2 && e & 8) {
      if (i)
        throw new D(u, t.startPosition, 0);
      let d = v(t, e, n, 0, 0, 1);
      return t.getToken() === 8391735 && t.report(33), t.assignable = 2, t.finishNode({
        type: "AwaitExpression",
        argument: d
      }, u);
    }
    if (e & 2)
      throw new D(u, t.startPosition, 98);
    return s;
  }
  function qt(t, e, n, i, o, l, u = 0) {
    let { tokenStart: f } = t;
    t.flags &= -4161, T(t, e | 32, 2162700);
    let c = [];
    if (t.getToken() !== 1074790415) {
      for (; t.getToken() === 134283267; ) {
        let { index: s, tokenStart: g, tokenIndex: d, tokenValue: h } = t, y = t.getToken(), w = j(t, e);
        if (Ze(t, s, d, h)) {
          if (e |= 1, t.flags & 128)
            throw new D(g, t.currentLocation, 66);
          if (t.flags & 64)
            throw new D(g, t.currentLocation, 9);
          if (t.flags & 4096)
            throw new D(g, t.currentLocation, 15);
          l?.reportScopeError();
        }
        c.push(ke(t, e, w, y, g));
      }
      if (e & 1 && (o && ((o & 537079808) === 537079808 && t.report(121), (o & 36864) === 36864 && t.report(40)), t.flags & 512 && t.report(121), t.flags & 256)) {
        if (t.strictReservedRange)
          throw new D(t.strictReservedRange[0], t.strictReservedRange[1], 120);
        t.report(120);
      }
    }
    for (t.flags = (t.flags | 512 | 256 | 64 | 4096) ^ 4928, t.destructible = (t.destructible | 256) ^ 256; t.getToken() !== 1074790415; )
      c.push(It(t, e, n, i, {}, 4));
    return T(t, u & 24 ? e | 32 : e, 1074790415), t.flags &= -4289, t.getToken() === 1077936155 && t.report(26), t.finishNode({
      type: "BlockStatement",
      body: c
    }, f);
  }
  function qi(t, e) {
    let { tokenStart: n } = t;
    switch (k(t, e), t.getToken()) {
      case 67108991:
        t.report(169);
      case 67174411: {
        (e & 512) === 0 && t.report(28), t.assignable = 2;
        break;
      }
      case 69271571:
      case 67108877: {
        (e & 256) === 0 && t.report(29), t.assignable = 1;
        break;
      }
      default:
        t.report(30, "super");
    }
    return t.finishNode({ type: "Super" }, n);
  }
  function v(t, e, n, i, o, l, u = 0) {
    let f = t.tokenStart, c = _(t, e, n, 2, 0, i, o, l, f, 0, u);
    return B(t, e, n, c, o, 0, f);
  }
  function vi(t, e, n, i) {
    (t.assignable & 2 || n.type === "ArrayExpression" || n.type === "ObjectExpression") && t.report(55);
    let o = t.getToken();
    return k(t, e), t.assignable = 2, t.finishNode({
      type: "UpdateExpression",
      argument: n,
      operator: P[o & 255],
      prefix: !1
    }, i);
  }
  function B(t, e, n, i, o, l, u) {
    if ((t.getToken() & 33619968) === 33619968 && (t.flags & 1) === 0)
      i = vi(t, e, i, u);
    else if ((t.getToken() & 67108864) === 67108864) {
      if ((t.flags & 16384) === 16384)
        return t.flags = (t.flags | 16384) ^ 16384, i;
      switch (e = (e | 131072) ^ 131072, t.getToken()) {
        case 67108877: {
          k(t, (e | 262144 | 8) ^ 8), e & 16 && t.getToken() === 131 && t.tokenValue === "super" && t.report(175), t.assignable = (t.flags & 2048) === 2048 ? 2 : 1;
          let f = vt(t, e | 64, n, 1);
          i = t.finishNode({
            type: "MemberExpression",
            object: i,
            computed: !1,
            property: f,
            optional: !1
          }, u);
          break;
        }
        case 69271571: {
          if ((t.flags & 8192) === 8192)
            return t.flags = (t.flags | 8192) ^ 8192, i;
          let f = !1;
          (t.flags & 2048) === 2048 && (f = !0, t.flags = (t.flags | 2048) ^ 2048), k(t, e | 32);
          let { tokenStart: c } = t, s = J(t, e, n, o, 1, c);
          T(t, e, 20), t.assignable = f ? 2 : 1, i = t.finishNode({
            type: "MemberExpression",
            object: i,
            computed: !0,
            property: s,
            optional: !1
          }, u), f && (t.flags |= 2048);
          break;
        }
        case 67174411: {
          if ((t.flags & 1024) === 1024)
            return t.flags = (t.flags | 1024) ^ 1024, i;
          let f = !1;
          (t.flags & 2048) === 2048 && (f = !0, t.flags = (t.flags | 2048) ^ 2048);
          let c = zt(t, e, n, o);
          !f && !(e & 1) && t.options.webcompat ? t.assignable = 4 : t.assignable = 2, i = t.finishNode({
            type: "CallExpression",
            callee: i,
            arguments: c,
            optional: !1
          }, u), f && (t.flags |= 2048);
          break;
        }
        case 67108991: {
          k(t, (e | 262144 | 8) ^ 8), t.flags |= 2048, t.assignable = 2, i = zi(t, e, n, i, u);
          break;
        }
        default:
          (t.flags & 2048) === 2048 && t.report(168), t.assignable = 2, i = t.finishNode({
            type: "TaggedTemplateExpression",
            tag: i,
            quasi: t.getToken() === 67174408 ? Te(t, e | 64, n) : be(t, e)
          }, u);
      }
      i = B(t, e, n, i, 0, 1, u);
    }
    return l === 0 && (t.flags & 2048) === 2048 && (t.flags = (t.flags | 2048) ^ 2048, i = t.finishNode({
      type: "ChainExpression",
      expression: i
    }, u)), i;
  }
  function zi(t, e, n, i, o) {
    let l = !1, u;
    if ((t.getToken() === 69271571 || t.getToken() === 67174411) && (t.flags & 2048) === 2048 && (l = !0, t.flags = (t.flags | 2048) ^ 2048), t.getToken() === 69271571) {
      k(t, e | 32);
      let { tokenStart: f } = t, c = J(t, e, n, 0, 1, f);
      T(t, e, 20), t.assignable = 2, u = t.finishNode({
        type: "MemberExpression",
        object: i,
        computed: !0,
        optional: !0,
        property: c
      }, o);
    } else if (t.getToken() === 67174411) {
      let f = zt(t, e, n, 0);
      t.assignable = 2, u = t.finishNode({
        type: "CallExpression",
        callee: i,
        arguments: f,
        optional: !0
      }, o);
    } else {
      let f = vt(t, e, n, 1);
      t.assignable = 2, u = t.finishNode({
        type: "MemberExpression",
        object: i,
        computed: !1,
        optional: !0,
        property: f
      }, o);
    }
    return l && (t.flags |= 2048), u;
  }
  function vt(t, e, n, i = 0) {
    return (t.getToken() & 143360) === 0 && t.getToken() !== -2147483527 && t.getToken() !== -2147483526 && (t.getToken() !== 131 || !i) && t.report(162), t.getToken() === 131 ? Xt(t, e, n, 0) : O(t, e);
  }
  function _i(t, e, n, i, o, l) {
    i && t.report(56), o || t.report(0);
    let u = t.getToken();
    k(t, e | 32);
    let f = v(t, e, n, 0, 0, 1);
    return t.assignable & 2 && t.report(55), t.assignable = 2, t.finishNode({
      type: "UpdateExpression",
      argument: f,
      operator: P[u & 255],
      prefix: !0
    }, l);
  }
  function _(t, e, n, i, o, l, u, f, c, s = 0, g = 0) {
    if ((t.getToken() & 143360) === 143360) {
      switch (t.getToken()) {
        case 209006:
        case -2147274642:
          return Ji(t, e, n, o, u, l, c);
        case 241771:
          return Xi(t, e, n, u, l, c);
        case 209005:
          return Ui(t, e, n, u, f, l, o, c);
      }
      let { tokenValue: d } = t, h = t.getToken(), y = O(t, e | 64);
      if (t.getToken() === 10)
        return f || t.report(0), Jt(t, e, h), (h & 36864) === 36864 && (t.flags |= 256), Lt(t, e, n, d, y, o, l, 0, c, s);
      if (e & 16 && !(e & 32768) && !(e & 8192) && t.tokenValue === "arguments" && !(s & 1 && t.getToken() === 21))
        throw new D(c, t.startPosition, 132);
      return (h & 255) === 73 && (e & 1 && t.report(115), i & 24 && t.report(100)), t.assignable = e & 1 && (h & 537079808) === 537079808 ? 2 : 1, y;
    }
    if ((t.getToken() & 134217728) === 134217728)
      return j(t, e);
    switch (t.getToken()) {
      case 33619993:
      case 33619994:
        return _i(t, e, n, o, f, c);
      case 16863276:
      case 16842798:
      case 16842799:
      case 25233968:
      case 25233969:
      case 16863275:
      case 16863277:
        return ji(t, e, n, f, u);
      case 86104:
        return un(t, e, n, 0, u, c);
      case 2162700:
        return Gi(t, e, n, l ? 0 : 1, u);
      case 69271571:
        return Qi(t, e, n, l ? 0 : 1, u);
      case 67174411:
        return xi(t, e, n, l, 1, c, s);
      case 86021:
      case 86022:
      case 86023:
        return Ki(t, e);
      case 86111:
        return Zi(t, e);
      case 65540:
        return e1(t, e);
      case 133:
        t.features & 1 || t.report(30, "@");
      case 86094:
        return n1(t, e, n, u, c);
      case 86109:
        return qi(t, e);
      case 67174409:
        return be(t, e);
      case 67174408:
        return Te(t, e, n);
      case 86107:
        return pi(t, e, n, u);
      case 134283389:
        return ln(t, e);
      case 131: {
        g || t.report(30, "PrivateField");
        let { tokenStart: d } = t, h = Xt(t, e, n, 0);
        if (t.getToken() !== 8673330)
          throw new D(d, t.startPosition, 151);
        return h;
      }
      case 86106:
        return $i(t, e, n, o, u, c);
      case 8456256:
        if (t.options.jsx)
          return $t(t, e, n, 0, t.tokenStart);
      default:
        if (mt(e, t.getToken()))
          return we(t, e, n, 0, l);
        t.report(30, P[t.getToken() & 255]);
    }
  }
  function $i(t, e, n, i, o, l) {
    let u = O(t, e);
    return t.getToken() === 67108877 ? on(t, e, u, l, n, o, i) : (i && t.report(144), u = ye(t, e, n, o, l), t.assignable = 2, B(t, e, n, u, o, 0, l));
  }
  function on(t, e, n, i, o, l = 0, u = 0) {
    let f = t.tokenStart, c = t.currentLocation;
    k(t, e);
    let s = t.getToken(), g = t.features & 2 && (s & -2147483648) === 0 && t.tokenValue === "defer", d = t.features & 4 && (s & -2147483648) === 0 && t.tokenValue === "source";
    if (g || d) {
      u && t.report(144), k(t, e);
      let h = ye(t, e, o, l, i, t.tokenValue);
      return t.assignable = 2, h;
    }
    if ((e & 2) === 0)
      throw new D(f, c, 171);
    return s !== 209031 && t.tokenValue !== "meta" ? t.report(176) : s & -2147483648 && t.report(177), t.assignable = 2, t.finishNode({
      type: "MetaProperty",
      meta: n,
      property: O(t, e)
    }, i);
  }
  function ye(t, e, n, i, o, l = null) {
    T(t, e | 32, 67174411), t.getToken() === 14 && t.report(145);
    let u = F(t, e, n, 1, i, t.tokenStart), f = null;
    if (t.getToken() === 18) {
      if (T(t, e, 18), t.getToken() !== 16) {
        let s = (e | 131072) ^ 131072;
        f = F(t, s, n, 1, i, t.tokenStart);
      }
      N(t, e, 18);
    }
    let c = {
      type: "ImportExpression",
      source: u,
      options: f,
      ...t.features & 2 || t.features & 4 ? { phase: l } : null
    };
    return T(t, e, 16), t.finishNode(c, o);
  }
  function oe(t, e) {
    if (!N(t, e, 20579))
      return [];
    T(t, e, 2162700);
    let n = [], i = /* @__PURE__ */ new Set();
    for (; t.getToken() !== 1074790415; ) {
      let o = t.tokenStart, l = Wi(t, e);
      T(t, e, 21);
      let u = Yi(t, e), f = l.type === "Literal" ? l.value : l.name;
      i.has(f) && t.report(147, f), i.add(f), n.push(t.finishNode({
        type: "ImportAttribute",
        key: l,
        value: u
      }, o)), t.getToken() !== 1074790415 && T(t, e, 18);
    }
    return T(t, e, 1074790415), n;
  }
  function Yi(t, e) {
    if (t.getToken() === 134283267)
      return j(t, e);
    t.report(30, P[t.getToken() & 255]);
  }
  function Wi(t, e) {
    if (t.getToken() === 134283267)
      return j(t, e);
    if (t.getToken() & 143360)
      return O(t, e);
    t.report(30, P[t.getToken() & 255]);
  }
  function Bt(t, e) {
    if (t.getToken() === 134283267)
      return t.tokenValue.isWellFormed() || t.report(173), j(t, e);
    if (t.getToken() & 143360)
      return O(t, e);
    t.report(30, P[t.getToken() & 255]);
  }
  function ln(t, e) {
    let { tokenRaw: n, tokenValue: i, tokenStart: o } = t;
    k(t, e), t.assignable = 2;
    let l = {
      type: "Literal",
      value: i,
      bigint: String(i)
    };
    return t.options.raw && (l.raw = n), t.finishNode(l, o);
  }
  function be(t, e) {
    t.assignable = 2;
    let { tokenValue: n, tokenRaw: i, tokenStart: o } = t;
    T(t, e, 67174409);
    let l = [Ft(t, n, i, o, !0)];
    return t.finishNode({
      type: "TemplateLiteral",
      expressions: [],
      quasis: l
    }, o);
  }
  function Te(t, e, n) {
    e = (e | 131072) ^ 131072;
    let { tokenValue: i, tokenRaw: o, tokenStart: l } = t;
    T(t, e & -65 | 32, 67174408);
    let u = [Ft(t, i, o, l, !1)], f = [
      J(t, e & -65, n, 0, 1, t.tokenStart)
    ];
    for (t.getToken() !== 1074790415 && t.report(83); t.setToken(Gn(t, e), !0) !== 67174409; ) {
      let { tokenValue: c, tokenRaw: s, tokenStart: g } = t;
      T(t, e & -65 | 32, 67174408), u.push(Ft(t, c, s, g, !1)), f.push(J(t, e, n, 0, 1, t.tokenStart)), t.getToken() !== 1074790415 && t.report(83);
    }
    {
      let { tokenValue: c, tokenRaw: s, tokenStart: g } = t;
      T(t, e, 67174409), u.push(Ft(t, c, s, g, !0));
    }
    return t.assignable = 2, t.finishNode({
      type: "TemplateLiteral",
      expressions: f,
      quasis: u
    }, l);
  }
  function Ft(t, e, n, i, o) {
    let l = t.finishNode({
      type: "TemplateElement",
      value: {
        cooked: e,
        raw: n
      },
      tail: o
    }, i), u = o ? 1 : 2, { ranges: f } = t.options;
    return f && (f.start && (l.start += 1), f.end && (l.end -= u), f.range && (l.range[0] += 1, l.range[1] -= u)), t.options.loc && (l.loc.start.column += 1, l.loc.end.column -= u), l;
  }
  function Hi(t, e, n) {
    let i = t.tokenStart;
    e = (e | 131072) ^ 131072, T(t, e | 32, 14);
    let o = F(t, e, n, 1, 0, t.tokenStart);
    return t.assignable = 1, t.finishNode({
      type: "SpreadElement",
      argument: o
    }, i);
  }
  function zt(t, e, n, i) {
    k(t, e | 32);
    let o = [];
    if (t.getToken() === 16)
      return k(t, e | 64), o;
    for (; t.getToken() !== 16 && (t.getToken() === 14 ? o.push(Hi(t, e, n)) : o.push(F(t, e, n, 1, i, t.tokenStart)), !(t.getToken() !== 18 || (k(t, e | 32), t.getToken() === 16))); )
      ;
    return T(t, e | 64, 16), o;
  }
  function O(t, e, n = 0) {
    let { tokenValue: i, tokenStart: o } = t;
    return k(t, e | (n ? 32 : 0)), t.finishNode({
      type: "Identifier",
      name: i
    }, o);
  }
  function j(t, e) {
    let { tokenValue: n, tokenRaw: i, tokenStart: o } = t;
    if (t.getToken() === 134283389)
      return ln(t, e);
    let l = {
      type: "Literal",
      value: n
    };
    return t.options.raw && (l.raw = i), k(t, e), t.assignable = 2, t.finishNode(l, o);
  }
  function Ki(t, e) {
    let n = t.tokenStart, i = P[t.getToken() & 255], l = {
      type: "Literal",
      value: t.getToken() === 86023 ? null : i === "true"
    };
    return t.options.raw && (l.raw = i), k(t, e), t.assignable = 2, t.finishNode(l, n);
  }
  function Zi(t, e) {
    let { tokenStart: n } = t;
    return k(t, e), t.assignable = 2, t.finishNode({
      type: "ThisExpression"
    }, n);
  }
  function nt(t, e, n, i, o, l, u, f, c = 0) {
    k(t, e | 32);
    let s = o ? se(t, e, 8391476) : 0, g = null, d, h = n ? t.createScope() : void 0;
    if (t.getToken() === 67174411)
      (l & 1) === 0 && t.report(39, "Function");
    else {
      let A = c & 4 && ((e & 8) === 0 || (e & 2) === 0) ? 4 : 64 | (u ? 1024 : 0) | (s ? 1024 : 0);
      Qe(t, e, t.getToken()), n && (n.addVarOrBlock(e, t.tokenValue, A, t.tokenStart, t.currentLocation, c), h = h?.createChildScope(128), l && l & 2 && t.declareUnboundVariable(t.tokenValue)), d = t.getToken(), t.getToken() & 143360 ? g = O(t, e) : t.report(30, P[t.getToken() & 255]);
    }
    e = (e | 28416) ^ 28416 | 65536 | (u ? 2048 : 0) | (s ? 1024 : 0) | (s ? 0 : 262144), h = h?.createChildScope(256);
    let y = cn(t, (e | 8192) & -524289, h, i, 0, 1), w = 524428, a = qt(t, (e | w) ^ w | 32768 | 4096, h?.createChildScope(64), i, d, h, 8);
    return t.finishNode({
      type: "FunctionDeclaration",
      id: g,
      params: y,
      body: a,
      async: u === 1,
      generator: s === 1
    }, f);
  }
  function un(t, e, n, i, o, l) {
    k(t, e | 32);
    let u = se(t, e, 8391476), f = (i ? 2048 : 0) | (u ? 1024 : 0), c = null, s, g = t.createScopeIfLexical(), d = 552704;
    t.getToken() & 143360 && (Qe(t, (e | d) ^ d | f, t.getToken()), g = g?.createChildScope(128), s = t.getToken(), c = O(t, e)), e = (e | d) ^ d | 65536 | f | (u ? 0 : 262144), g = g?.createChildScope(256);
    let h = cn(t, (e | 8192) & -524289, g, n, o, 1), y = qt(t, e & -131229 | 32768 | 4096, g?.createChildScope(64), n, s, g);
    return t.assignable = 2, t.finishNode({
      type: "FunctionExpression",
      id: c,
      params: h,
      body: y,
      async: i === 1,
      generator: u === 1
    }, l);
  }
  function Qi(t, e, n, i, o) {
    let l = $(t, e, void 0, n, i, o, 0, 2);
    return t.destructible & 64 && t.report(63), t.destructible & 8 && t.report(62), l.type === "ArrayExpression" && (t.assignable = 2), l;
  }
  function $(t, e, n, i, o, l, u, f, c = 0) {
    let { tokenStart: s } = t;
    k(t, e | 32);
    let g = [], d = 0;
    for (e = (e | 131072) ^ 131072; t.getToken() !== 20; )
      if (N(t, e | 32, 18))
        g.push(null);
      else {
        let y, { tokenStart: w, tokenValue: a, currentLocation: A } = t, E = t.getToken();
        if (E & 143360)
          if (y = _(t, e, i, f, 0, 1, l, 1, w), t.getToken() === 1077936155) {
            t.assignable & 2 && t.report(26), k(t, e | 32), n?.addVarOrBlock(e, a, f, w, A, c);
            let C = F(t, e, i, 1, l, t.tokenStart);
            y = t.finishNode(u ? {
              type: "AssignmentPattern",
              left: y,
              right: C
            } : {
              type: "AssignmentExpression",
              operator: "=",
              left: y,
              right: C
            }, w), d |= (t.destructible & 256 ? 256 : 0) | (t.destructible & 128 ? 128 : 0);
          } else t.getToken() === 18 || t.getToken() === 20 ? (t.assignable & 2 ? d |= 16 : n?.addVarOrBlock(e, a, f, w, A, c), d |= (t.destructible & 256 ? 256 : 0) | (t.destructible & 128 ? 128 : 0)) : (d |= f & 1 ? 32 : (f & 2) === 0 ? 16 : 0, y = B(t, e, i, y, l, 0, w), t.getToken() !== 18 && t.getToken() !== 20 ? (t.getToken() !== 1077936155 && (d |= 16), y = M(t, e, i, l, u, w, y)) : t.getToken() !== 1077936155 && (d |= t.assignable & 1 ? 32 : 16));
        else E & 2097152 ? (y = t.getToken() === 2162700 ? Y(t, e, n, i, 0, l, u, f, c) : $(t, e, n, i, 0, l, u, f, c), d |= t.destructible, t.assignable = t.destructible & 16 ? 2 : 1, t.getToken() === 18 || t.getToken() === 20 ? t.assignable & 2 && (d |= 16) : t.destructible & 8 ? t.report(71) : (y = B(t, e, i, y, l, 0, w), d = t.assignable & 2 ? 16 : 0, t.getToken() !== 18 && t.getToken() !== 20 ? y = M(t, e, i, l, u, w, y) : t.getToken() !== 1077936155 && (d |= t.assignable & 1 ? 32 : 16))) : E === 14 ? (y = yt(t, e, n, i, 20, f, 0, l, u, c), d |= t.destructible, t.getToken() !== 18 && t.getToken() !== 20 && t.report(30, P[t.getToken() & 255])) : (y = v(t, e, i, 1, 0, 1, e & 131072 ? 0 : 1), t.getToken() !== 18 && t.getToken() !== 20 ? (t.getToken() !== 1077936155 && (d |= 16), y = M(t, e, i, l, u, w, y), (f & 3) === 0 && E === 67174411 && (d |= 16)) : t.assignable & 2 ? d |= 16 : E === 67174411 && (d |= t.assignable & 1 && f & 3 ? 32 : 16));
        if (g.push(y), N(t, e | 32, 18)) {
          if (t.getToken() === 20)
            break;
        } else
          break;
      }
    T(t, e, 20);
    let h = t.finishNode({
      type: u ? "ArrayPattern" : "ArrayExpression",
      elements: g
    }, s);
    return !o && t.getToken() & 4194304 ? fn(t, e, i, d, l, u, s, h) : (t.destructible = d, h);
  }
  function fn(t, e, n, i, o, l, u, f) {
    t.getToken() !== 1077936155 && t.report(26), k(t, e | 32), i & 16 && t.report(26), l || Z(t, f);
    let { tokenStart: c } = t, s = F(t, e, n, 1, o, c);
    return t.destructible = (i | 64 | 8) ^ 72 | (t.destructible & 128 ? 128 : 0) | (t.destructible & 256 ? 256 : 0), t.finishNode(l ? {
      type: "AssignmentPattern",
      left: f,
      right: s
    } : {
      type: "AssignmentExpression",
      left: f,
      operator: "=",
      right: s
    }, u);
  }
  function yt(t, e, n, i, o, l, u, f, c, s = 0) {
    let { tokenStart: g } = t;
    k(t, e | 32);
    let d = null, h = 0, { tokenValue: y, tokenStart: w, currentLocation: a } = t, A = t.getToken();
    if (A & 143360)
      t.assignable = 1, d = _(t, e, i, l, 0, 1, f, 1, w), A = t.getToken(), d = B(t, e, i, d, f, 0, w), t.getToken() !== 18 && t.getToken() !== o && (t.assignable & 2 && t.getToken() === 1077936155 && t.report(71), h |= 16, d = M(t, e, i, f, c, w, d)), t.assignable & 2 ? h |= 16 : A === o || A === 18 ? n?.addVarOrBlock(e, y, l, w, a, s) : h |= 32, h |= t.destructible & 128 ? 128 : 0;
    else if (A === o)
      t.report(41);
    else if (A & 2097152)
      d = t.getToken() === 2162700 ? Y(t, e, n, i, 1, f, c, l, s) : $(t, e, n, i, 1, f, c, l, s), A = t.getToken(), A !== 1077936155 && A !== o && A !== 18 ? (t.destructible & 8 && t.report(71), d = B(t, e, i, d, f, 0, w), h |= t.assignable & 1 ? 0 : 16, (t.getToken() & 4194304) === 4194304 ? (t.getToken() !== 1077936155 && (h |= 16), d = M(t, e, i, f, c, w, d)) : ((t.getToken() & 8388608) === 8388608 && (d = et(t, e, i, 1, w, 4, A, d)), N(t, e | 32, 22) && (d = lt(t, e, i, d, w)), h |= t.assignable & 1 ? 32 : 16)) : h |= o === 1074790415 && A !== 1077936155 ? 16 : t.destructible;
    else {
      h |= 32, d = v(t, e, i, 1, f, 1, e & 131072 ? 0 : 1);
      let E = t.getToken();
      return E === 1077936155 ? (t.assignable & 2 && t.report(26), d = M(t, e, i, f, c, w, d), h |= 16) : (E === 18 ? h |= 16 : E !== o && (d = M(t, e, i, f, c, w, d)), h |= t.assignable & 1 ? 32 : 16), t.destructible = h, t.getToken() !== o && t.getToken() !== 18 && t.report(163), t.finishNode({
        type: c ? "RestElement" : "SpreadElement",
        argument: d
      }, g);
    }
    if (t.getToken() !== o)
      if (l & 1 && (h |= u ? 16 : 32), N(t, e | 32, 1077936155)) {
        h & 16 && t.report(26), Z(t, d);
        let E = F(t, e, i, 1, f, t.tokenStart);
        d = t.finishNode(c ? {
          type: "AssignmentPattern",
          left: d,
          right: E
        } : {
          type: "AssignmentExpression",
          left: d,
          operator: "=",
          right: E
        }, w), h = 16;
      } else
        h |= 16;
    return t.destructible = h, t.finishNode({
      type: c ? "RestElement" : "SpreadElement",
      argument: d
    }, g);
  }
  function K(t, e, n, i, o, l) {
    let u = 11264 | ((i & 64) === 0 ? 16896 : 0);
    e = (e | u) ^ u | (i & 8 ? 1024 : 0) | (i & 16 ? 2048 : 0) | (i & 64 ? 16384 : 0) | 256 | 32768 | 65536;
    let f = t.createScopeIfLexical(256), c = ri(t, (e | 8192) & -524289, f, n, i, 1, o);
    f = f?.createChildScope(64);
    let s = qt(t, e & -655501 | 32768 | 4096, f, n, void 0, f?.parent);
    return t.finishNode({
      type: "FunctionExpression",
      params: c,
      body: s,
      async: (i & 16) > 0,
      generator: (i & 8) > 0,
      id: null
    }, l);
  }
  function Gi(t, e, n, i, o) {
    let l = Y(t, e, void 0, n, i, o, 0, 2);
    return t.destructible & 64 && t.report(63), t.destructible & 8 && t.report(62), l.type === "ObjectExpression" && (t.assignable = 2), l;
  }
  function Y(t, e, n, i, o, l, u, f, c = 0) {
    let { tokenStart: s } = t;
    k(t, e);
    let g = [], d = 0, h = 0;
    for (e = (e | 131072) ^ 131072; t.getToken() !== 1074790415; ) {
      let { tokenValue: w, tokenStart: a, currentLocation: A } = t, E = t.getToken();
      if (E === 14)
        g.push(yt(t, e, n, i, 1074790415, f, 0, l, u, c));
      else {
        let C = 0, I = null, b;
        if (t.getToken() & 143360 || t.getToken() === -2147483527 || t.getToken() === -2147483526)
          if (t.getToken() === -2147483526 && (d |= 16), I = O(t, e), t.getToken() === 18 || t.getToken() === 1074790415 || t.getToken() === 1077936155) {
            if (C |= 4, e & 16 && !(e & 32768) && !(e & 8192) && w === "arguments")
              throw new D(a, A, 132);
            if (e & 1 && (E & 537079808) === 537079808 ? d |= 16 : st(t, e, f, E, 0), n?.addVarOrBlock(e, w, f, a, A, c), N(t, e | 32, 1077936155)) {
              d |= 8;
              let S = F(t, e, i, 1, l, t.tokenStart);
              d |= (t.destructible & 256 ? 256 : 0) | (t.destructible & 128 ? 128 : 0), b = t.finishNode({
                type: "AssignmentPattern",
                left: t.cloneIdentifier(I),
                right: S
              }, a);
            } else
              d |= ((E & 255) === 110 ? 128 : 0) | (E === -2147483527 ? 16 : 0), b = t.cloneIdentifier(I);
          } else if (N(t, e | 32, 21)) {
            let { tokenStart: S, currentLocation: Q } = t;
            if (w === "__proto__" && h++, t.getToken() & 143360) {
              let it = t.getToken(), G = t.tokenValue;
              b = _(t, e, i, f, 0, 1, l, 1, S);
              let U = t.getToken();
              b = B(t, e, i, b, l, 0, S), t.getToken() === 18 || t.getToken() === 1074790415 ? U === 1077936155 || U === 1074790415 || U === 18 ? (d |= t.destructible & 128 ? 128 : 0, t.assignable & 2 ? d |= 16 : (it & 143360) === 143360 && n?.addVarOrBlock(e, G, f, S, Q, c)) : d |= t.assignable & 1 ? 32 : 16 : (t.getToken() & 4194304) === 4194304 ? (t.assignable & 2 ? d |= 16 : U !== 1077936155 ? d |= 32 : n?.addVarOrBlock(e, G, f, S, Q, c), b = M(t, e, i, l, u, S, b)) : (d |= 16, (t.getToken() & 8388608) === 8388608 && (b = et(t, e, i, 1, S, 4, U, b)), N(t, e | 32, 22) && (b = lt(t, e, i, b, S)));
            } else (t.getToken() & 2097152) === 2097152 ? (b = t.getToken() === 69271571 ? $(t, e, n, i, 0, l, u, f, c) : Y(t, e, n, i, 0, l, u, f, c), d = t.destructible, t.assignable = d & 16 ? 2 : 1, t.getToken() === 18 || t.getToken() === 1074790415 ? t.assignable & 2 && (d |= 16) : t.destructible & 8 ? t.report(71) : (b = B(t, e, i, b, l, 0, S), d = t.assignable & 2 ? 16 : 0, (t.getToken() & 4194304) === 4194304 ? b = Vt(t, e, i, l, u, S, b) : ((t.getToken() & 8388608) === 8388608 && (b = et(t, e, i, 1, S, 4, E, b)), N(t, e | 32, 22) && (b = lt(t, e, i, b, S)), d |= t.assignable & 1 ? 32 : 16))) : (b = v(t, e, i, 1, l, 1, e & 131072 ? 0 : 1), d |= t.assignable & 1 ? 32 : 16, t.getToken() === 18 || t.getToken() === 1074790415 ? t.assignable & 2 && (d |= 16) : (b = B(t, e, i, b, l, 0, S), d = t.assignable & 2 ? 16 : 0, t.getToken() !== 18 && E !== 1074790415 && (t.getToken() !== 1077936155 && (d |= 16), b = M(t, e, i, l, u, S, b))));
          } else t.getToken() === 69271571 ? (d |= 16, E === 209005 && (C |= 16), C |= (E === 209008 ? 256 : E === 209009 ? 512 : 1) | 2, I = gt(t, e, i, l), d |= t.assignable, b = K(t, e, i, C, l, t.tokenStart)) : t.getToken() & 143360 ? (d |= 16, E === -2147483527 && t.report(95), E === 209005 ? (t.flags & 1 && t.report(134), C |= 17) : E === 209008 ? C |= 256 : E === 209009 ? C |= 512 : t.report(0), I = O(t, e), b = K(t, e, i, C, l, t.tokenStart)) : t.getToken() === 67174411 ? (d |= 16, C |= 1, b = K(t, e, i, C, l, t.tokenStart)) : t.getToken() === 8391476 ? (d |= 16, E === 209008 ? t.report(42) : E === 209009 ? t.report(43) : E !== 209005 && t.report(30, P[52]), k(t, e), C |= 9 | (E === 209005 ? 16 : 0), t.getToken() & 143360 ? I = O(t, e) : (t.getToken() & 134217728) === 134217728 ? I = j(t, e) : t.getToken() === 69271571 ? (C |= 2, I = gt(t, e, i, l), d |= t.assignable) : t.report(30, P[t.getToken() & 255]), b = K(t, e, i, C, l, t.tokenStart)) : (t.getToken() & 134217728) === 134217728 ? (E === 209005 && (C |= 16), C |= E === 209008 ? 256 : E === 209009 ? 512 : 1, d |= 16, I = j(t, e), b = K(t, e, i, C, l, t.tokenStart)) : t.report(135);
        else if ((t.getToken() & 134217728) === 134217728)
          if (I = j(t, e), t.getToken() === 21) {
            T(t, e | 32, 21);
            let { tokenStart: S } = t;
            if (w === "__proto__" && h++, t.getToken() & 143360) {
              b = _(t, e, i, f, 0, 1, l, 1, S);
              let { tokenValue: Q, tokenStart: it, currentLocation: G } = t, U = t.getToken();
              b = B(t, e, i, b, l, 0, S), t.getToken() === 18 || t.getToken() === 1074790415 ? U === 1077936155 || U === 1074790415 || U === 18 ? t.assignable & 2 ? d |= 16 : n?.addVarOrBlock(e, Q, f, it, G, c) : d |= t.assignable & 1 ? 32 : 16 : t.getToken() === 1077936155 ? (t.assignable & 2 && (d |= 16), b = M(t, e, i, l, u, S, b)) : (d |= 16, b = M(t, e, i, l, u, S, b));
            } else (t.getToken() & 2097152) === 2097152 ? (b = t.getToken() === 69271571 ? $(t, e, n, i, 0, l, u, f, c) : Y(t, e, n, i, 0, l, u, f, c), d = t.destructible, t.assignable = d & 16 ? 2 : 1, t.getToken() === 18 || t.getToken() === 1074790415 ? t.assignable & 2 && (d |= 16) : (t.destructible & 8) !== 8 && (b = B(t, e, i, b, l, 0, S), d = t.assignable & 2 ? 16 : 0, (t.getToken() & 4194304) === 4194304 ? b = Vt(t, e, i, l, u, S, b) : ((t.getToken() & 8388608) === 8388608 && (b = et(t, e, i, 1, S, 4, E, b)), N(t, e | 32, 22) && (b = lt(t, e, i, b, S)), d |= t.assignable & 1 ? 32 : 16))) : (b = v(t, e, i, 1, 0, 1, e & 131072 ? 0 : 1), d |= t.assignable & 1 ? 32 : 16, t.getToken() === 18 || t.getToken() === 1074790415 ? t.assignable & 2 && (d |= 16) : (b = B(t, e, i, b, l, 0, S), d = t.assignable & 1 ? 0 : 16, t.getToken() !== 18 && t.getToken() !== 1074790415 && (t.getToken() !== 1077936155 && (d |= 16), b = M(t, e, i, l, u, S, b))));
          } else t.getToken() === 67174411 ? (C |= 1, b = K(t, e, i, C, l, t.tokenStart), d = 16) : t.report(136);
        else if (t.getToken() === 69271571)
          if (I = gt(t, e, i, l), d |= t.destructible & 256 ? 256 : 0, C |= 2, t.getToken() === 21) {
            k(t, e | 32);
            let { tokenStart: S, tokenValue: Q, currentLocation: it } = t, G = t.getToken();
            if (t.getToken() & 143360) {
              b = _(t, e, i, f, 0, 1, l, 1, S);
              let U = t.getToken();
              b = B(t, e, i, b, l, 0, S), (t.getToken() & 4194304) === 4194304 ? (d |= t.assignable & 1 ? U === 1077936155 ? 0 : 32 : 16, b = Vt(t, e, i, l, u, S, b)) : t.getToken() === 18 || t.getToken() === 1074790415 ? U === 1077936155 || U === 1074790415 || U === 18 ? t.assignable & 2 ? d |= 16 : (G & 143360) === 143360 && n?.addVarOrBlock(e, Q, f, S, it, c) : d |= t.assignable & 1 ? 32 : 16 : (d |= 16, b = M(t, e, i, l, u, S, b));
            } else (t.getToken() & 2097152) === 2097152 ? (b = t.getToken() === 69271571 ? $(t, e, n, i, 0, l, u, f, c) : Y(t, e, n, i, 0, l, u, f, c), d = t.destructible, t.assignable = d & 16 ? 2 : 1, t.getToken() === 18 || t.getToken() === 1074790415 ? t.assignable & 2 && (d |= 16) : d & 8 ? t.report(62) : (b = B(t, e, i, b, l, 0, S), d = t.assignable & 2 ? d | 16 : 0, (t.getToken() & 4194304) === 4194304 ? (t.getToken() !== 1077936155 && (d |= 16), b = Vt(t, e, i, l, u, S, b)) : ((t.getToken() & 8388608) === 8388608 && (b = et(t, e, i, 1, S, 4, E, b)), N(t, e | 32, 22) && (b = lt(t, e, i, b, S)), d |= t.assignable & 1 ? 32 : 16))) : (b = v(t, e, i, 1, 0, 1, e & 131072 ? 0 : 1), d |= t.assignable & 1 ? 32 : 16, t.getToken() === 18 || t.getToken() === 1074790415 ? t.assignable & 2 && (d |= 16) : (b = B(t, e, i, b, l, 0, S), d = t.assignable & 1 ? 0 : 16, t.getToken() !== 18 && t.getToken() !== 1074790415 && (t.getToken() !== 1077936155 && (d |= 16), b = M(t, e, i, l, u, S, b))));
          } else t.getToken() === 67174411 ? (C |= 1, b = K(t, e, i, C, l, t.tokenStart), d = 16) : t.report(44);
        else if (E === 8391476)
          if (T(t, e | 32, 8391476), C |= 8, t.getToken() & 143360) {
            let S = t.getToken();
            if (I = O(t, e), C |= 1, t.getToken() === 67174411)
              d |= 16, b = K(t, e, i, C, l, t.tokenStart);
            else
              throw new D(t.tokenStart, t.currentLocation, S === 209005 ? 46 : S === 209008 || t.getToken() === 209009 ? 45 : 47, P[S & 255]);
          } else (t.getToken() & 134217728) === 134217728 ? (d |= 16, I = j(t, e), C |= 1, b = K(t, e, i, C, l, t.tokenStart)) : t.getToken() === 69271571 ? (d |= 16, C |= 3, I = gt(t, e, i, l), b = K(t, e, i, C, l, t.tokenStart)) : t.report(128);
        else
          t.report(30, P[E & 255]);
        d |= t.destructible & 128 ? 128 : 0, t.destructible = d, g.push(t.finishNode({
          type: "Property",
          key: I,
          value: b,
          kind: C & 768 ? C & 512 ? "set" : "get" : "init",
          computed: (C & 2) > 0,
          method: (C & 1) > 0,
          shorthand: (C & 4) > 0
        }, a));
      }
      if (d |= t.destructible, t.getToken() !== 18)
        break;
      k(t, e);
    }
    T(t, e, 1074790415), h > 1 && (d |= 64);
    let y = t.finishNode({
      type: u ? "ObjectPattern" : "ObjectExpression",
      properties: g
    }, s);
    return !o && t.getToken() & 4194304 ? fn(t, e, i, d, l, u, s, y) : (t.destructible = d, y);
  }
  function ri(t, e, n, i, o, l, u) {
    T(t, e, 67174411);
    let f = [];
    if (t.flags = (t.flags | 128) ^ 128, t.strictReservedRange = null, t.firstAwaitLocation = null, t.firstYieldLocation = null, t.getToken() === 16)
      return o & 512 && t.report(37, "Setter", "one", ""), k(t, e), f;
    o & 256 && t.report(37, "Getter", "no", "s"), o & 512 && t.getToken() === 14 && t.report(38), e = (e | 131072) ^ 131072;
    let c = 0, s = 0;
    for (; t.getToken() !== 18; ) {
      let g = null, { tokenStart: d } = t;
      if (t.getToken() & 143360 ? ((e & 1) === 0 && ((t.getToken() & 36864) === 36864 && (t.flags |= 256, t.strictReservedRange ?? (t.strictReservedRange = [d, t.currentLocation])), (t.getToken() & 537079808) === 537079808 && (t.flags |= 512)), g = Ee(t, e, n, l)) : (t.getToken() === 2162700 ? g = Y(t, e, n, i, 1, u, 1, l) : t.getToken() === 69271571 ? g = $(t, e, n, i, 1, u, 1, l) : t.getToken() === 14 && (g = yt(t, e, n, i, 16, l, 0, u, 1)), s = 1, t.destructible & 48 && t.report(50)), t.getToken() === 1077936155) {
        k(t, e | 32), s = 1;
        let h = F(t, e, i, 1, 0, t.tokenStart);
        g = t.finishNode({
          type: "AssignmentPattern",
          left: g,
          right: h
        }, d);
      }
      if (c++, f.push(g), !N(t, e, 18) || t.getToken() === 16)
        break;
    }
    return o & 512 && c !== 1 && t.report(37, "Setter", "one", ""), n?.reportScopeError(), s && (t.flags |= 128), T(t, e, 16), f;
  }
  function gt(t, e, n, i) {
    k(t, e | 32);
    let o = F(t, (e | 131072) ^ 131072, n, 1, i, t.tokenStart);
    return T(t, e, 20), o;
  }
  function xi(t, e, n, i, o, l, u) {
    t.flags = (t.flags | 128) ^ 128;
    let f = t.tokenStart;
    k(t, e | 32 | 262144);
    let c = t.createScopeIfLexical()?.createChildScope(512);
    if (e = (e | 131072) ^ 131072, N(t, e, 16))
      return Ut(t, e, c, n, [], i, 0, l, u);
    let s = 0, g = t.destructible & 384;
    t.destructible &= -385;
    let d = t.firstAwaitLocation;
    t.firstAwaitLocation = null;
    let h = t.firstYieldLocation;
    t.firstYieldLocation = null;
    let y, w = [], a = 0, A = 0, E = 0, C = t.tokenStart;
    for (t.assignable = 1; t.getToken() !== 16; ) {
      let { tokenStart: I, currentLocation: b } = t, S = t.getToken();
      if (S & 143360)
        c?.addBlockName(e, t.tokenValue, 1, I, b), (S & 537079808) === 537079808 ? A = 1 : (S & 36864) === 36864 && (E = 1), y = _(t, e, n, o, 0, 1, 1, 1, I, 0), t.getToken() === 16 || t.getToken() === 18 ? t.assignable & 2 && (s |= 16, A = 1) : (t.getToken() === 1077936155 ? A = 1 : s |= 16, y = B(t, e, n, y, 1, 0, I), t.getToken() !== 16 && t.getToken() !== 18 && (y = M(t, e, n, 1, 0, I, y)));
      else if ((S & 2097152) === 2097152)
        y = S === 2162700 ? Y(t, e | 262144, c, n, 0, 1, 0, o) : $(t, e | 262144, c, n, 0, 1, 0, o), s |= t.destructible, A = 1, t.assignable = 2, t.getToken() !== 16 && t.getToken() !== 18 && (s & 8 && t.report(124), y = B(t, e, n, y, 0, 0, I), s |= 16, t.getToken() !== 16 && t.getToken() !== 18 && (y = M(t, e, n, 0, 0, I, y)));
      else if (S === 14) {
        y = yt(t, e, c, n, 16, o, 0, 1, 0), t.destructible & 16 && t.report(74), A = 1, a && (t.getToken() === 16 || t.getToken() === 18) && w.push(y), s |= 8;
        break;
      } else {
        if (s |= 16, y = F(t, e, n, 1, 1, I), a && (t.getToken() === 16 || t.getToken() === 18) && w.push(y), t.getToken() === 18 && (a || (a = 1, w = [y])), a) {
          for (; N(t, e | 32, 18); )
            w.push(F(t, e, n, 1, 1, t.tokenStart));
          t.assignable = 2, y = t.finishNode({
            type: "SequenceExpression",
            expressions: w
          }, C);
        }
        return T(t, e | 64, 16), t.destructible = s | g, d && (t.firstAwaitLocation = d), h && (t.firstYieldLocation = h), t.options.preserveParens ? t.finishNode({
          type: "ParenthesizedExpression",
          expression: y
        }, f) : y;
      }
      if (a && (t.getToken() === 16 || t.getToken() === 18) && w.push(y), !N(t, e | 32, 18))
        break;
      if (a || (a = 1, w = [y]), t.getToken() === 16) {
        s |= 8;
        break;
      }
    }
    if (a && (t.assignable = 2, y = t.finishNode({
      type: "SequenceExpression",
      expressions: w
    }, C)), T(t, e | 64, 16), s & 16 && s & 8 && t.report(153), s |= (t.destructible & 256 ? 256 : 0) | (t.destructible & 128 ? 128 : 0), t.getToken() === 10) {
      if (s & 48 && t.report(49), e & 2050 && s & 128) {
        let I = t.firstAwaitLocation;
        if (I)
          throw new D(I.start, I.end, 31);
        t.report(31);
      }
      if (e & 1025 && s & 256) {
        let I = t.firstYieldLocation;
        if (I)
          throw new D(I.start, I.end, 32);
        t.report(32);
      }
      return A && (t.flags |= 128), E && (t.flags |= 256), t.destructible |= g, d && (t.firstAwaitLocation = d), h && (t.firstYieldLocation = h), Ut(t, e, c, n, a ? w : [y], i, 0, l, u);
    }
    return s & 64 && t.report(63), s & 8 && t.report(146), t.destructible = (t.destructible | 256) ^ 256 | s | g, d && (t.firstAwaitLocation = d), h && (t.firstYieldLocation = h), t.options.preserveParens ? t.finishNode({
      type: "ParenthesizedExpression",
      expression: y
    }, f) : y;
  }
  function we(t, e, n, i = 0, o = 1) {
    let { tokenValue: l, tokenStart: u, currentLocation: f } = t, c = 0, s = 0;
    (t.getToken() & 537079808) === 537079808 ? c = 1 : (t.getToken() & 36864) === 36864 && (s = 1);
    let g = O(t, e, i);
    if (t.assignable = 1, t.getToken() === 10) {
      o || t.report(57);
      let d = t.options.lexical ? At(t, e, l, u, f) : void 0;
      return c && (t.flags |= 128), s && (t.flags |= 256), bt(t, e, d, n, [g], 0, u);
    }
    return g;
  }
  function Lt(t, e, n, i, o, l, u, f, c, s = 0) {
    u || t.report(57), l && t.report(51), t.flags &= -129;
    let g = t.options.lexical ? At(t, e, i, c, t.currentLocation) : void 0;
    return bt(t, e, g, n, [o], f, c, s);
  }
  function Ut(t, e, n, i, o, l, u, f, c = 0) {
    l || t.report(57);
    for (let s = 0; s < o.length; ++s)
      Z(t, o[s]);
    return bt(t, e, n, i, o, u, f, c);
  }
  function bt(t, e, n, i, o, l, u, f = 0) {
    t.flags & 1 && t.report(48), T(t, e | 32, 10);
    let c = 535560;
    e = (e | c) ^ c | (l ? 2048 : 0);
    let s = t.getToken() !== 2162700, g;
    if (n?.reportScopeError(), s)
      t.flags = (t.flags | 512 | 256 | 64 | 4096) ^ 4928, g = F(t, e, i, 1, 0, t.tokenStart);
    else {
      n = n?.createChildScope(64);
      let d = 131212;
      switch (g = qt(t, (e | d) ^ d | 4096, n, i, void 0, void 0, 16), t.getToken()) {
        case 69271571:
          (t.flags & 1) === 0 && t.report(118), t.flags |= 8192;
          break;
        case 67108877:
        case 67108991:
        case 67174409:
        case 67174408:
        case 22:
          t.report(119);
        case 67174411:
          (t.flags & 1) === 0 && t.report(118), t.flags |= 1024;
          break;
      }
      (t.getToken() & 8388608) === 8388608 && (t.flags & 1) === 0 && (t.getToken() !== 8673330 || f !== 32) && t.report(30, P[t.getToken() & 255]), (t.getToken() & 33619968) === 33619968 && t.report(127);
    }
    return t.assignable = 2, t.finishNode({
      type: "ArrowFunctionExpression",
      params: o,
      body: g,
      async: l === 1,
      expression: s,
      generator: !1
    }, u);
  }
  function cn(t, e, n, i, o, l) {
    T(t, e, 67174411), t.flags = (t.flags | 128) ^ 128, t.strictReservedRange = null, t.firstAwaitLocation = null, t.firstYieldLocation = null;
    let u = [];
    if (N(t, e, 16))
      return u;
    e = (e | 131072) ^ 131072;
    let f = 0;
    for (; t.getToken() !== 18; ) {
      let c, { tokenStart: s } = t, g = t.getToken();
      if (g & 143360 ? ((e & 1) === 0 && ((g & 36864) === 36864 && (t.flags |= 256, t.strictReservedRange ?? (t.strictReservedRange = [s, t.currentLocation])), (g & 537079808) === 537079808 && (t.flags |= 512)), c = Ee(t, e, n, l | 1)) : (g === 2162700 ? c = Y(t, e, n, i, 1, o, 1, l) : g === 69271571 ? c = $(t, e, n, i, 1, o, 1, l) : g === 14 ? c = yt(t, e, n, i, 16, l, 0, o, 1) : t.report(30, P[g & 255]), f = 1, t.destructible & 48 && t.report(50)), t.getToken() === 1077936155) {
        k(t, e | 32), f = 1;
        let d = F(t, e, i, 1, o, t.tokenStart);
        c = t.finishNode({
          type: "AssignmentPattern",
          left: c,
          right: d
        }, s);
      }
      if (u.push(c), !N(t, e, 18) || t.getToken() === 16)
        break;
    }
    return f && (t.flags |= 128), (f || e & 1) && n?.reportScopeError(), T(t, e, 16), u;
  }
  function Mt(t, e, n, i, o, l) {
    let u = t.getToken();
    if (u & 67108864) {
      if (u === 67108877) {
        k(t, e | 262144), t.assignable = 1;
        let f = vt(t, e, n, 1);
        return Mt(t, e, n, t.finishNode({
          type: "MemberExpression",
          object: i,
          computed: !1,
          property: f,
          optional: !1
        }, l), 0, l);
      } else if (u === 69271571) {
        k(t, e | 32);
        let { tokenStart: f } = t, c = J(t, e, n, o, 1, f);
        return T(t, e, 20), t.assignable = 1, Mt(t, e, n, t.finishNode({
          type: "MemberExpression",
          object: i,
          computed: !0,
          property: c,
          optional: !1
        }, l), 0, l);
      } else if (u === 67174408 || u === 67174409)
        return t.assignable = 2, Mt(t, e, n, t.finishNode({
          type: "TaggedTemplateExpression",
          tag: i,
          quasi: t.getToken() === 67174408 ? Te(t, e | 64, n) : be(t, e | 64)
        }, l), 0, l);
    }
    return i;
  }
  function pi(t, e, n, i) {
    let { tokenStart: o } = t, l = O(t, e | 32), { tokenStart: u } = t;
    if (N(t, e, 67108877)) {
      if (e & 65536 && t.getToken() === 209030)
        return t.assignable = 2, t1(t, e, l, o);
      t.report(94);
    }
    t.assignable = 2, (t.getToken() & 16842752) === 16842752 && t.report(65, P[t.getToken() & 255]);
    let f = _(t, e, n, 2, 1, 0, i, 1, u);
    e = (e | 131072) ^ 131072;
    let c = Mt(t, e, n, f, i, u);
    return t.getToken() === 67108991 && t.report(170), t.assignable = 2, t.finishNode({
      type: "NewExpression",
      callee: c,
      arguments: t.getToken() === 67174411 ? zt(t, e, n, i) : []
    }, o);
  }
  function t1(t, e, n, i) {
    let o = O(t, e);
    return t.finishNode({
      type: "MetaProperty",
      meta: n,
      property: o
    }, i);
  }
  function dn(t, e, n, i, o) {
    return (t.getToken() & 255) === 110 && t.report(31), e & 1025 && t.getToken() === 241771 && t.report(32), Jt(t, e, t.getToken()), (t.getToken() & 36864) === 36864 && (t.flags |= 256), Lt(t, e & -524289 | 2048, n, t.tokenValue, O(t, e), 0, i, 1, o);
  }
  function ae(t, e, n, i, o, l, u, f) {
    k(t, e | 32);
    let c = t.createScopeIfLexical()?.createChildScope(512), s = t.firstAwaitLocation;
    t.firstAwaitLocation = null;
    let g = t.firstYieldLocation;
    if (t.firstYieldLocation = null, e = (e | 131072) ^ 131072, N(t, e, 16))
      return t.getToken() === 10 ? (u & 1 && t.report(48), Ut(t, e, c, n, [], o, 1, f)) : (!(e & 1) && t.options.webcompat ? t.assignable = 4 : t.assignable = 2, s && (t.firstAwaitLocation = s), g && (t.firstYieldLocation = g), t.finishNode({
        type: "CallExpression",
        callee: i,
        arguments: [],
        optional: !1
      }, f));
    let d = 0, h, y = 0;
    t.destructible = (t.destructible | 256 | 128) ^ 384;
    let w = [];
    for (; t.getToken() !== 16; ) {
      let { tokenStart: a, currentLocation: A } = t, E = t.getToken();
      if (E & 143360)
        c?.addBlockName(e, t.tokenValue, l, a, A), (E & 537079808) === 537079808 ? t.flags |= 512 : (E & 36864) === 36864 && (t.flags |= 256), h = _(t, e, n, l, 0, 1, 1, 1, a), t.getToken() === 16 || t.getToken() === 18 ? t.assignable & 2 && (d |= 16, y = 1) : (t.getToken() === 1077936155 ? y = 1 : d |= 16, h = B(t, e, n, h, 1, 0, a), t.getToken() !== 16 && t.getToken() !== 18 && (h = M(t, e, n, 1, 0, a, h)));
      else if (E & 2097152)
        h = E === 2162700 ? Y(t, e, c, n, 0, 1, 0, l) : $(t, e, c, n, 0, 1, 0, l), d |= t.destructible, y = 1, t.getToken() !== 16 && t.getToken() !== 18 && (d & 8 && t.report(124), h = B(t, e, n, h, 0, 0, a), d |= 16, (t.getToken() & 8388608) === 8388608 && (h = et(t, e, n, 1, f, 4, E, h)), N(t, e | 32, 22) && (h = lt(t, e, n, h, f)));
      else if (E === 14)
        h = yt(t, e, c, n, 16, l, 1, 1, 0), d |= (t.getToken() === 16 ? 0 : 16) | t.destructible, y = 1;
      else {
        for (h = F(t, e, n, 1, 0, a), d = 0, w.push(h); N(t, e | 32, 18); )
          w.push(F(t, e, n, 1, 0, a));
        return d |= t.assignable, T(t, e, 16), t.destructible = d | 16, !(e & 1) && t.options.webcompat ? t.assignable = 4 : t.assignable = 2, s && (t.firstAwaitLocation = s), g && (t.firstYieldLocation = g), t.finishNode({
          type: "CallExpression",
          callee: i,
          arguments: w,
          optional: !1
        }, f);
      }
      if (w.push(h), !N(t, e | 32, 18))
        break;
    }
    if (T(t, e, 16), d |= (t.destructible & 256 ? 256 : 0) | (t.destructible & 128 ? 128 : 0), t.getToken() === 10) {
      if (d & 48 && t.report(27), (t.flags & 1 || u & 1) && t.report(48), d & 128) {
        let a = t.firstAwaitLocation;
        if (a)
          throw new D(a.start, a.end, 31);
        t.report(31);
      }
      if (e & 1025 && d & 256) {
        let a = t.firstYieldLocation;
        if (a)
          throw new D(a.start, a.end, 32);
        t.report(32);
      }
      return y && (t.flags |= 128), Ut(t, e | 2048, c, n, w, o, 1, f);
    }
    return d & 64 && t.report(63), d & 8 && t.report(62), !(e & 1) && t.options.webcompat ? t.assignable = 4 : t.assignable = 2, s && (t.firstAwaitLocation = s), g && (t.firstYieldLocation = g), t.finishNode({
      type: "CallExpression",
      callee: i,
      arguments: w,
      optional: !1
    }, f);
  }
  function e1(t, e) {
    let { tokenRaw: n, tokenRegExp: i, tokenValue: o, tokenStart: l } = t;
    k(t, e), t.assignable = 2;
    let u = {
      type: "Literal",
      value: o,
      regex: i
    };
    return t.options.raw && (u.raw = n), t.finishNode(u, l);
  }
  function le(t, e, n, i, o) {
    let l, u;
    t.leadingDecorators.decorators.length ? (l = t.leadingDecorators.start, u = [...t.leadingDecorators.decorators], t.leadingDecorators.decorators.length = 0) : (l = t.tokenStart, u = _t(t, e, i)), e = (e | 16384 | 1) ^ 16384, T(t, e, 86094);
    let f = null, c = null, { tokenValue: s, tokenStart: g, currentLocation: d } = t;
    t.getToken() & 4096 && t.getToken() !== 20565 ? (Ge(t, e, t.getToken()) && t.report(120), (t.getToken() & 537079808) === 537079808 && t.report(121), n && (n.addBlockName(e, s, 32, g, d), o && o & 2 && t.declareUnboundVariable(s)), f = O(t, e)) : (o & 1) === 0 && t.report(39, "Class");
    let h = e;
    N(t, e | 32, 20565) ? (c = v(t, e, i, 0, 0, 0), h |= 512) : h = (h | 512) ^ 512;
    let y = gn(t, h, e, n, i, 2, 0, 8);
    return t.finishNode({
      type: "ClassDeclaration",
      id: f,
      superClass: c,
      body: y,
      ...t.features & 1 ? { decorators: u } : null
    }, l);
  }
  function n1(t, e, n, i, o) {
    let l = null, u = null, f = _t(t, e, n);
    e = (e | 1 | 16384) ^ 16384, T(t, e, 86094), t.getToken() & 4096 && t.getToken() !== 20565 && (Ge(t, e, t.getToken()) && t.report(120), (t.getToken() & 537079808) === 537079808 && t.report(121), l = O(t, e));
    let c = e;
    N(t, e | 32, 20565) ? (u = v(t, e, n, 0, i, 0), c |= 512) : c = (c | 512) ^ 512;
    let s = gn(t, c, e, void 0, n, 2, i);
    return t.assignable = 2, t.finishNode({
      type: "ClassExpression",
      id: l,
      superClass: u,
      body: s,
      ...t.features & 1 ? { decorators: f } : null
    }, o);
  }
  function _t(t, e, n) {
    let i = [];
    if (t.features & 1)
      for (; t.getToken() === 133; )
        i.push(i1(t, e, n));
    return i;
  }
  function i1(t, e, n) {
    let i = t.tokenStart;
    k(t, e | 32);
    let o = t.tokenStart, l;
    if (t.getToken() === 67174411)
      l = _(t, e, n, 2, 0, 1, 0, 1, i);
    else {
      let u = t.getToken();
      ((u & 143360) !== 143360 && !mt(e, u) || e & 1 && (u & 36864) === 36864) && t.report(30, P[u & 255]), u === 209006 && e & 2050 && t.report(112), u === 241771 && e & 1024 && t.report(97, "yield");
      let f = O(t, e | 64);
      for (; t.getToken() === 67108877; ) {
        k(t, (e | 262144 | 8) ^ 8);
        let c = vt(t, e | 64, n, 1);
        f = t.finishNode({
          type: "MemberExpression",
          object: f,
          computed: !1,
          property: c,
          optional: !1
        }, o);
      }
      if (l = f, t.getToken() === 67174411) {
        let c = zt(t, e, n, 0);
        l = t.finishNode({
          type: "CallExpression",
          callee: f,
          arguments: c,
          optional: !1
        }, o);
      }
    }
    return t.finishNode({
      type: "Decorator",
      expression: l
    }, i);
  }
  function gn(t, e, n, i, o, l, u, f = 0) {
    let { tokenStart: c } = t, s = t.createPrivateScopeIfLexical(o);
    T(t, e | 32, 2162700);
    let g = 655360;
    e = (e | g) ^ g;
    let d = t.flags & 32;
    t.flags = (t.flags | 32) ^ 32;
    let h = [];
    for (; t.getToken() !== 1074790415; ) {
      let y = t.tokenStart, w = _t(t, e, s);
      if (w.length > 0 && t.tokenValue === "constructor" && t.report(111), t.getToken() === 1074790415 && t.report(110), N(t, e, 1074790417)) {
        w.length > 0 && t.report(122);
        continue;
      }
      h.push(sn(t, e, i, s, n, l, w, 0, u, w.length > 0 ? y : t.tokenStart));
    }
    return T(t, f & 8 ? e | 32 : e, 1074790415), s?.validatePrivateIdentifierRefs(), t.flags = t.flags & -33 | d, t.finishNode({
      type: "ClassBody",
      body: h
    }, c);
  }
  function sn(t, e, n, i, o, l, u, f, c, s) {
    let g = f ? 32 : 0, d = null, h = t.getToken();
    if (h & 176128 || h === -2147483527)
      switch (d = O(t, e), h) {
        case 36970:
          if (!f && t.getToken() !== 67174411 && (t.getToken() & 1048576) !== 1048576 && t.getToken() !== 1077936155)
            return sn(t, e, n, i, o, l, u, 1, c, s);
          break;
        case 209005:
          if (t.getToken() !== 67174411 && (t.flags & 1) === 0) {
            if ((t.getToken() & 1073741824) === 1073741824)
              return ot(t, e, i, d, g, u, s);
            g |= 16 | (se(t, e, 8391476) ? 8 : 0);
          }
          break;
        case 209008:
          if (t.getToken() !== 67174411) {
            if (t.getToken() === 8391476 && t.flags & 1 || (t.getToken() & 1073741824) === 1073741824)
              return ot(t, e, i, d, g, u, s);
            g |= 256;
          }
          break;
        case 209009:
          if (t.getToken() !== 67174411) {
            if (t.getToken() === 8391476 && t.flags & 1 || (t.getToken() & 1073741824) === 1073741824)
              return ot(t, e, i, d, g, u, s);
            g |= 512;
          }
          break;
        case 209010:
          if (t.getToken() !== 67174411 && (t.flags & 1) === 0) {
            if ((t.getToken() & 1073741824) === 1073741824)
              return ot(t, e, i, d, g, u, s);
            t.features & 1 && (g |= 1024);
          }
          break;
      }
    else if (h === 69271571)
      g |= 2, d = gt(t, o, i, c);
    else if ((h & 134217728) === 134217728)
      d = j(t, e);
    else if (h === 8391476)
      g |= 8, k(t, e);
    else if (t.getToken() === 131)
      g |= 8192, d = Xt(t, e | 16, i, 768);
    else if ((t.getToken() & 1073741824) === 1073741824)
      g |= 128;
    else {
      if (f && h === 2162700)
        return Li(t, e | 16, n, i, s);
      h === -2147483526 ? d = O(t, e) : t.report(30, P[t.getToken() & 255]);
    }
    if (g & 1816 && (t.getToken() & 143360 || t.getToken() === -2147483527 || t.getToken() === -2147483526 ? d = O(t, e) : (t.getToken() & 134217728) === 134217728 ? d = j(t, e) : t.getToken() === 69271571 ? (g |= 2, d = gt(t, o, i, 0)) : t.getToken() === 131 ? (g |= 8192, d = Xt(t, e, i, g)) : t.report(137)), (g & 2) === 0 && (t.tokenValue === "constructor" ? ((t.getToken() & 1073741824) === 1073741824 ? t.report(131) : (g & 32) === 0 && t.getToken() === 67174411 && (g & 920 ? t.report(53, "accessor") : (e & 512) === 0 && (t.flags & 32 ? t.report(54) : t.flags |= 32)), g |= 64) : (g & 8192) === 0 && g & 32 && t.tokenValue === "prototype" && t.report(52)), g & 1024 || t.getToken() !== 67174411 && (g & 768) === 0)
      return ot(t, e, i, d, g, u, s);
    let y = K(t, e | 16, i, g, c, t.tokenStart);
    return t.finishNode({
      type: "MethodDefinition",
      kind: (g & 32) === 0 && g & 64 ? "constructor" : g & 256 ? "get" : g & 512 ? "set" : "method",
      static: (g & 32) > 0,
      computed: (g & 2) > 0,
      key: d,
      value: y,
      ...t.features & 1 ? { decorators: u } : null
    }, s);
  }
  function Xt(t, e, n, i) {
    let { tokenStart: o } = t;
    k(t, e);
    let { tokenValue: l } = t;
    return l === "constructor" && t.report(130), t.options.lexical && (n || t.report(4, l), i ? n.addPrivateIdentifier(l, i) : n.addPrivateIdentifierRef(l)), k(t, e), t.finishNode({
      type: "PrivateIdentifier",
      name: l
    }, o);
  }
  function ot(t, e, n, i, o, l, u) {
    let f = null;
    if (o & 8 && t.report(0), t.getToken() === 1077936155) {
      k(t, e | 32);
      let { tokenStart: c } = t;
      t.getToken() === 537079928 && t.report(121);
      let s = 44040 | ((o & 64) === 0 ? 16896 : 0);
      e = (e | s) ^ s | (o & 8 ? 1024 : 0) | (o & 16 ? 2048 : 0) | (o & 64 ? 16384 : 0) | 256 | 65536, f = _(t, e | 16, n, 2, 0, 1, 0, 1, c, 0, 1), ((t.getToken() & 1073741824) !== 1073741824 || (t.getToken() & 4194304) === 4194304) && (f = B(t, e | 16, n, f, 0, 0, c), f = M(t, e | 16, n, 0, 0, c, f));
    }
    return X(t, e), t.finishNode({
      type: o & 1024 ? "AccessorProperty" : "PropertyDefinition",
      key: i,
      value: f,
      static: (o & 32) > 0,
      computed: (o & 2) > 0,
      ...t.features & 1 ? { decorators: l } : null
    }, u);
  }
  function hn(t, e, n, i, o, l = 0) {
    if (t.getToken() & 143360 || (e & 1) === 0 && t.getToken() === -2147483526)
      return Ee(t, e, n, o, l);
    (t.getToken() & 2097152) !== 2097152 && t.report(30, P[t.getToken() & 255]);
    let u = t.getToken() === 69271571 ? $(t, e, n, i, 1, 0, 1, o, l) : Y(t, e, n, i, 1, 0, 1, o, l);
    return t.destructible & 16 && t.report(50), t.destructible & 32 && t.report(50), u;
  }
  function Ee(t, e, n, i, o = 0) {
    let l = t.getToken();
    e & 1 && ((l & 537079808) === 537079808 ? t.report(121) : ((l & 36864) === 36864 || l === -2147483526) && t.report(120)), (l & 20480) === 20480 && t.report(102), l === 241771 && (e & 1024 && t.report(32), e & 2 && t.report(113)), (l & 255) === 73 && i & 24 && t.report(100), l === 209006 && (e & 2048 && t.report(178), e & 2 && t.report(112));
    let { tokenValue: u, tokenStart: f, currentLocation: c } = t;
    return k(t, e), n?.addVarOrBlock(e, u, i, f, c, o), t.finishNode({
      type: "Identifier",
      name: u
    }, f);
  }
  function $t(t, e, n, i, o) {
    if (i || T(t, e, 8456256), t.getToken() === 8390721) {
      let c = o1(t, o), [s, g] = c1(t, e, n, i);
      return t.finishNode({
        type: "JSXFragment",
        openingFragment: c,
        children: s,
        closingFragment: g
      }, o);
    }
    t.getToken() === 8457014 && t.report(30, P[t.getToken() & 255]);
    let l = null, u = [], f = s1(t, e, n, i, o);
    if (!f.selfClosing) {
      [u, l] = f1(t, e, n, i);
      let c = at(l.name);
      at(f.name) !== c && t.report(157, c);
    }
    return t.finishNode({
      type: "JSXElement",
      children: u,
      openingElement: f,
      closingElement: l
    }, o);
  }
  function o1(t, e) {
    return kt(t), t.finishNode({
      type: "JSXOpeningFragment"
    }, e);
  }
  function l1(t, e, n, i) {
    T(t, e, 8457014);
    let o = kn(t, e);
    return t.getToken() !== 8390721 && t.report(25, P[65]), n ? kt(t) : k(t, e), t.finishNode({
      type: "JSXClosingElement",
      name: o
    }, i);
  }
  function u1(t, e, n, i) {
    return T(t, e, 8457014), t.getToken() !== 8390721 && t.report(25, P[65]), n ? kt(t) : k(t, e), t.finishNode({
      type: "JSXClosingFragment"
    }, i);
  }
  function f1(t, e, n, i) {
    let o = [];
    for (; ; ) {
      let l = d1(t, e, n, i);
      if (l.type === "JSXClosingElement")
        return [o, l];
      o.push(l);
    }
  }
  function c1(t, e, n, i) {
    let o = [];
    for (; ; ) {
      let l = g1(t, e, n, i);
      if (l.type === "JSXClosingFragment")
        return [o, l];
      o.push(l);
    }
  }
  function d1(t, e, n, i) {
    if (t.getToken() === 138)
      return mn(t);
    if (t.getToken() === 2162700)
      return Ce(t, e, n, 1, 0);
    if (t.getToken() === 8456256) {
      let { tokenStart: o } = t;
      return k(t, e), t.getToken() === 8457014 ? l1(t, e, i, o) : $t(t, e, n, 1, o);
    }
    t.report(0);
  }
  function g1(t, e, n, i) {
    if (t.getToken() === 138)
      return mn(t);
    if (t.getToken() === 2162700)
      return Ce(t, e, n, 1, 0);
    if (t.getToken() === 8456256) {
      let { tokenStart: o } = t;
      return k(t, e), t.getToken() === 8457014 ? u1(t, e, i, o) : $t(t, e, n, 1, o);
    }
    t.report(0);
  }
  function mn(t) {
    let e = t.tokenStart;
    kt(t);
    let n = {
      type: "JSXText",
      value: t.tokenValue
    };
    return t.options.raw && (n.raw = t.tokenRaw), t.finishNode(n, e);
  }
  function s1(t, e, n, i, o) {
    (t.getToken() & 143360) !== 143360 && (t.getToken() & 4096) !== 4096 && t.report(0);
    let l = kn(t, e), u = m1(t, e, n), f = t.getToken() === 8457014;
    return f && T(t, e | 1048576, 8457014), t.getToken() !== 8390721 && t.report(25, P[65]), i || !f ? kt(t) : k(t, e), t.finishNode({
      type: "JSXOpeningElement",
      name: l,
      attributes: u,
      selfClosing: f
    }, o);
  }
  function kn(t, e) {
    let { tokenStart: n } = t;
    xt(t);
    let i = Yt(t, e);
    if (t.getToken() === 21)
      return yn(t, e, i, n);
    for (; N(t, e, 67108877); )
      xt(t), i = h1(t, e, i, n);
    return i;
  }
  function h1(t, e, n, i) {
    let o = Yt(t, e);
    return t.finishNode({
      type: "JSXMemberExpression",
      object: n,
      property: o
    }, i);
  }
  function m1(t, e, n) {
    let i = [];
    for (; t.getToken() !== 8457014 && t.getToken() !== 8390721 && t.getToken() !== 1048576; )
      i.push(y1(t, e, n));
    return i;
  }
  function k1(t, e, n) {
    let i = t.tokenStart;
    k(t, e), T(t, e, 14);
    let o = F(t, e, n, 1, 0, t.tokenStart);
    return T(t, e, 1074790415), t.finishNode({
      type: "JSXSpreadAttribute",
      argument: o
    }, i);
  }
  function y1(t, e, n) {
    let { tokenStart: i } = t;
    if (t.getToken() === 2162700)
      return k1(t, e, n);
    xt(t);
    let o = null, l = Yt(t, e);
    if (t.getToken() === 21 && (l = yn(t, e, l, i)), t.getToken() === 1077936155)
      switch (ei(t, e)) {
        case 134283267:
          o = j(t, e);
          break;
        case 8456256:
          o = $t(t, e, n, 0, t.tokenStart);
          break;
        case 2162700:
          o = Ce(t, e, n, 0, 1);
          break;
        default:
          t.report(156);
      }
    return t.finishNode({
      type: "JSXAttribute",
      value: o,
      name: l
    }, i);
  }
  function yn(t, e, n, i) {
    T(t, e, 21);
    let o = Yt(t, e);
    return t.finishNode({
      type: "JSXNamespacedName",
      namespace: n,
      name: o
    }, i);
  }
  function Ce(t, e, n, i, o) {
    let { tokenStart: l } = t;
    k(t, e | 32);
    let { tokenStart: u } = t;
    if (t.getToken() === 14)
      return b1(t, e, n, l);
    let f;
    return t.getToken() === 1074790415 ? (o && t.report(159), f = T1(t, {
      index: t.startIndex,
      line: t.startLine,
      column: t.startColumn
    })) : f = F(t, e, n, 1, 0, u), t.getToken() !== 1074790415 && t.report(25, P[15]), i ? kt(t) : k(t, e), t.finishNode({
      type: "JSXExpressionContainer",
      expression: f
    }, l);
  }
  function b1(t, e, n, i) {
    T(t, e, 14);
    let o = F(t, e, n, 1, 0, t.tokenStart);
    return T(t, e, 1074790415), t.finishNode({
      type: "JSXSpreadChild",
      expression: o
    }, i);
  }
  function T1(t, e) {
    return t.finishNode({
      type: "JSXEmptyExpression"
    }, e, t.tokenStart);
  }
  function Yt(t, e) {
    let n = t.tokenStart;
    t.getToken() & 143360 || t.report(30, P[t.getToken() & 255]);
    let { tokenValue: i } = t;
    return k(t, e | 1048576), t.finishNode({
      type: "JSXIdentifier",
      name: i
    }, n);
  }
  var { version: R1 } = jn;
  function ct(t, e) {
    return ci(t, e);
  }

  // src/utils.ts
  function x(t, e) {
    if (Array.isArray(e))
      return Array.isArray(t) ? e.length === t.length && e.every((n, i) => x(t[i], n)) : !1;
    if (typeof e == "object") {
      if (!t)
        return !e;
      if ("or" in e)
        return e.or.some((n) => x(t, n));
      if ("anykey" in e && Array.isArray(e.anykey)) {
        let n = Array.isArray(t) ? t : Object.values(t);
        return e.anykey.every(
          (i) => n.some(
            (o) => x(o, i)
          )
        );
      }
      for (let [n, i] of Object.entries(e))
        if (!x(t[n], i))
          return !1;
      return !0;
    }
    return e === t;
  }
  function Se(t) {
    return ct(t).body[0].expression;
  }

  // src/yt/solver/nsig.ts
  var w1 = {
    or: [
      {
        type: "ExpressionStatement",
        expression: {
          type: "AssignmentExpression",
          operator: "=",
          left: {
            or: [{ type: "Identifier" }, { type: "MemberExpression" }]
          },
          right: {
            type: "FunctionExpression",
            async: !1
          }
        }
      },
      {
        type: "FunctionDeclaration",
        async: !1,
        id: { type: "Identifier" }
      },
      {
        type: "VariableDeclaration",
        declarations: {
          anykey: [
            {
              type: "VariableDeclarator",
              init: {
                type: "FunctionExpression",
                async: !1
              }
            }
          ]
        }
      }
    ]
  }, a1 = {
    type: "ExpressionStatement",
    expression: {
      type: "CallExpression",
      callee: {
        type: "MemberExpression",
        object: { type: "Identifier" },
        property: {},
        optional: !1
      },
      arguments: [
        {
          type: "Literal",
          value: "alr"
        },
        {
          type: "Literal",
          value: "yes"
        }
      ],
      optional: !1
    }
  }, E1 = {
    type: "CallExpression",
    callee: {
      type: "MemberExpression",
      property: { type: "Identifier", name: "split" },
      object: { type: "Literal" }
    },
    arguments: [{ type: "Literal" }]
  };
  function C1(t) {
    return t.type === "VariableDeclaration" ? t.declarations.map((e) => e.init).filter((e) => !!e) : t.type === "ExpressionStatement" && t.expression.type === "AssignmentExpression" ? [t.expression.right] : [];
  }
  function bn(t) {
    for (let e of t.slice(0, 30))
      for (let n of C1(e)) {
        let i = null;
        if (n.type === "ArrayExpression" && n.elements.length > 500)
          i = n.elements.map(
            (o) => o && o.type === "Literal" && typeof o.value == "string" ? o.value : ""
          );
        else if (x(n, E1)) {
          let o = n, l = o.callee.object.value, u = o.arguments[0].value;
          typeof l == "string" && typeof u == "string" && (i = l.split(u));
        }
        if (i) {
          let o = i.indexOf("set"), l = i.indexOf("alr"), u = i.indexOf("yes");
          if (o !== -1 && l !== -1 && u !== -1)
            return [o, o ^ l, l ^ u];
        }
      }
    return null;
  }
  function Tn(t, e, n) {
    if (!x(t, w1))
      return null;
    let i = S1(t);
    for (let { name: o, statements: l } of i) {
      if (x(l, {
        anykey: [a1]
      }))
        return Ht(o);
      if (e) {
        let u = O1(o, l, e, n);
        if (u)
          return u;
      }
    }
    return null;
  }
  function S1(t) {
    let e = [];
    if (t.type === "FunctionDeclaration")
      t.id && t.body?.body && e.push({
        name: t.id,
        statements: t.body?.body
      });
    else if (t.type === "ExpressionStatement") {
      if (t.expression.type !== "AssignmentExpression")
        return [];
      let n = t.expression.left, i = t.expression.right;
      n && (n.type === "CallExpression" || n.type === "Identifier" || n.type === "MemberExpression") && i?.body?.body && !i.async && e.push({
        name: n,
        statements: i.body.body
      });
    } else if (t.type === "VariableDeclaration")
      for (let n of t.declarations) {
        let i = n.id, o = n.init;
        i && i.type === "Identifier" && o?.body?.body && !o.async && e.push({
          name: i,
          statements: o.body.body
        });
      }
    return e;
  }
  function Tt(t) {
    return typeof t == "object" && t !== null && "type" in t;
  }
  function Wt(t) {
    if (!t) return null;
    if (t.type === "Literal" && typeof t.value == "number")
      return { val: t.value, isXor: !1 };
    if (t.type === "MemberExpression" && t.computed)
      return Wt(t.property);
    if (t.type === "BinaryExpression" && t.operator === "^") {
      if (t.right.type === "Literal" && typeof t.right.value == "number")
        return { val: t.right.value, isXor: !0 };
      if (t.left.type === "Literal" && typeof t.left.value == "number")
        return { val: t.left.value, isXor: !0 };
    }
    return null;
  }
  function A1(t) {
    let e = !1;
    function n(i) {
      if (!e) {
        if (i?.type === "NewExpression" && i.arguments?.length >= 2 && (i.arguments[1]?.type === "Literal" && i.arguments[1].value === !0 || i.arguments[1]?.type === "UnaryExpression" && i.arguments[1].operator === "!" && i.arguments[1].argument.type === "Literal" && i.arguments[1].argument.value === 0)) {
          e = !0;
          return;
        }
        for (let o of Object.values(i))
          if (Array.isArray(o))
            for (let l of o)
              Tt(l) && n(l);
          else Tt(o) && n(o);
      }
    }
    return n(t), e;
  }
  function I1(t, e) {
    let n = null;
    function i(o) {
      if (!n) {
        if (o.type === "CallExpression" && o.callee.type === "MemberExpression" && o.arguments?.length >= 2) {
          let l = Wt(o.callee.property), u = Wt(o.arguments[0]), f = Wt(o.arguments[1]);
          if (l !== null && u !== null && f !== null && (l.val ^ u.val) === e[1] && (u.val ^ f.val) === e[2]) {
            if (!l.isXor && !u.isXor && !f.isXor) {
              n = { key: 0, isDirect: !0 };
              return;
            }
            n = { key: l.val ^ e[0], isDirect: !1 };
            return;
          }
        }
        for (let l of Object.values(o))
          if (Array.isArray(l))
            for (let u of l)
              Tt(u) && i(u);
          else Tt(l) && i(l);
      }
    }
    return i(t), n;
  }
  function wn(t) {
    if (t.type === "Identifier") return t.name;
    if (t.type === "MemberExpression" && t.property.type === "Identifier")
      return t.property.name;
    if (t.type === "SequenceExpression") {
      let e = t.expressions[t.expressions.length - 1];
      return e ? wn(e) : null;
    }
    return null;
  }
  function L1(t, e) {
    let n = t[0], i = t[1];
    return n?.type !== "Literal" || typeof n.value != "number" ? null : i?.type === "Literal" && typeof i.value == "number" && ((n.value ^ i.value) === e || n.value + i.value === e || n.value - i.value === e) ? [n.value, i.value] : n.value === e ? [n.value] : null;
  }
  function N1(t, e, n) {
    let i = null;
    function o(l) {
      if (!i) {
        if (l.type === "CallExpression" && wn(l.callee) === e && l.arguments?.length) {
          let u = L1(l.arguments, n);
          if (u) {
            i = u;
            return;
          }
        }
        for (let u of Object.values(l))
          if (Array.isArray(u))
            for (let f of u)
              Tt(f) && o(f);
          else Tt(u) && o(u);
      }
    }
    for (let l of t)
      if (o(l), i) break;
    return i;
  }
  function D1(t, e) {
    let n = null;
    if (t.type === "VariableDeclaration") {
      for (let i of t.declarations)
        if (i.init) {
          n = i.init;
          break;
        }
    } else t.type === "ExpressionStatement" && t.expression.type === "AssignmentExpression" && (n = t.expression.right);
    if (!n) return null;
    if (n.type === "MemberExpression")
      return `${H(n)} = ${e}`;
    if (n.type === "BinaryExpression") {
      let i = n.left.type === "MemberExpression", o = i ? n.left : n.right, l = i ? n.right : n.left;
      if (o.type !== "MemberExpression" || l?.type !== "Literal" || typeof l.value != "number")
        return null;
      let u = l.value;
      switch (n.operator) {
        case "%":
          return `${H(o)} = ${u > e ? e : e + u}`;
        case "^":
          return `${H(o)} = ${e ^ u}`;
        case "+":
          return `${H(o)} = ${e - u}`;
        case "-":
          return `${H(o)} = ${i ? e + u : u - e}`;
        case "&":
        case "|":
          return `${H(o)} = ${e}`;
      }
    }
    return null;
  }
  function O1(t, e, n, i) {
    let o = {
      type: "BlockStatement",
      body: e
    };
    if (!A1(o)) return null;
    let l = I1(o, n);
    if (!l) return null;
    if (l.isDirect)
      return Ht(t);
    if (i) {
      let u = t.type === "Identifier" ? t.name : t.type === "MemberExpression" && t.property.type === "Identifier" ? t.property.name : null;
      if (u) {
        let f = N1(i, u, l.key);
        if (f)
          return Ht(t, f);
      }
    }
    for (let u of e.slice(0, 5)) {
      let f = D1(u, l.key);
      if (f)
        return Ht(t, void 0, f);
    }
    return null;
  }
  function Ht(t, e, n) {
    let i = e && e.length ? `${e.join(", ")}, ` : "", o = n ? `${n};
  ` : "";
    return Se(`
({sig, n}) => {
  ${o}const url = (${H(t)})(${i}"https://youtube.com/watch?v=yt-dlp-wins", "s", sig ? encodeURIComponent(sig) : undefined);
  url.set("n", n);
  const proto = Object.getPrototypeOf(url);
  const keys = Object.keys(proto).concat(Object.getOwnPropertyNames(proto));
  for (const key of keys) {
    if (!["constructor", "set", "get", "clone"].includes(key)) {
      url[key]();
      break;
    }
  }
  const s = url.get("s");
  return {
    sig: s ? decodeURIComponent(s) : null,
    n: url.get("n") ?? null,
  };
}
`);
  }

  // src/yt/solver/setup.ts
  var P1 = ct(`
if (typeof globalThis.XMLHttpRequest === "undefined") {
    globalThis.XMLHttpRequest = { prototype: {} };
}
if (typeof URL === "undefined") {
    globalThis.location = {
        hash: "",
        host: "www.youtube.com",
        hostname: "www.youtube.com",
        href: "https://www.youtube.com/watch?v=yt-dlp-wins",
        origin: "https://www.youtube.com",
        password: "",
        pathname: "/watch",
        port: "",
        protocol: "https:",
        search: "?v=yt-dlp-wins",
        username: "",
    };
} else {
    globalThis.location = new URL("https://www.youtube.com/watch?v=yt-dlp-wins");
}
if (typeof globalThis.document === "undefined") {
    globalThis.document = Object.create(null);
}
if (typeof globalThis.navigator === "undefined") {
    globalThis.navigator = Object.create(null);
}
if (typeof globalThis.self === "undefined") {
    globalThis.self = globalThis;
}
if (typeof globalThis.window === "undefined") {
    globalThis.window = globalThis;
}
globalThis.window.location = globalThis.location;
`).body;

  // src/yt/solver/solvers.ts
  function En(t) {
    let e = {
      n: [],
      sig: []
    }, n = bn(t);
    for (let i of t) {
      let o = Tn(i, n, t);
      o && (e.n.push(
        an(o, {
          type: "Identifier",
          name: "n"
        })
      ), e.sig.push(
        an(o, {
          type: "Identifier",
          name: "sig"
        })
      ));
    }
    return e;
  }
  function an(t, e) {
    return {
      type: "ArrowFunctionExpression",
      params: [e],
      body: {
        type: "MemberExpression",
        object: {
          type: "CallExpression",
          callee: t,
          arguments: [
            {
              type: "ObjectExpression",
              properties: [
                {
                  type: "Property",
                  key: e,
                  value: e,
                  kind: "init",
                  computed: !1,
                  method: !1,
                  shorthand: !0
                }
              ]
            }
          ],
          optional: !1
        },
        computed: !1,
        property: e,
        optional: !1
      },
      async: !1,
      expression: !0,
      generator: !1
    };
  }

  // entry.ts
  function V1(t) {
    let e = En(ct(t).body);
    return ["sig", "n"].map((n) => {
      if (!e[n].length) throw Error("No solver");
      let i = e[n].map((o) => H(o)).join(",");
      return `_result.${n}=function(INPUT){const values=new Set();for(const fn of [${i}]){try{values.add(fn(INPUT));}catch(e){}}if(values.size!==1)throw Error('Missing or ambiguous solvers');return values.values().next().value;};`;
    }).join("");
  }
  return Dn(B1);
})();

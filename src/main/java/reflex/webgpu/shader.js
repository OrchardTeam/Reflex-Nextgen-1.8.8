/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

const TOKENS = /(\d+\.\d*(?:[eE][+-]?\d+)?|\.\d+(?:[eE][+-]?\d+)?|\d+[eE][+-]?\d+|0x[0-9a-fA-F]+u?|\d+u?)|([A-Za-z_]\w*)|(<<=|>>=|\+\+|--|<<|>>|<=|>=|==|!=|&&|\|\||\^\^|[-+*\/%&|^]=|[-+*\/%<>=!&|^~?:;,.(){}\[\]])/g;

function tokenize(line) {
    return line.match(TOKENS) || [];
}

//who tf came up with #ifdef
class Preprocessor {
    constructor() {
        this.macros = new Map();
    }

    run(source) {
        const lines = source.replace(/\/\*[\s\S]*?\*\//g, (text) => text.replace(/[^\n]/g, ""))
            .replace(/\/\/[^\n]*/g, "").replace(/\\\r?\n/g, "").split(/\r?\n/);
        const out = [];
        const stack = [];
        const on = () => stack.every((each) => each.on);
        for (const line of lines) {
            const found = /^\s*#\s*(\w+)\s*(.*)$/.exec(line);
            if (!found) {
                if (on()) {
                    out.push(...tokenize(line));
                }
                continue;
            }
            const rest = found[2].trim();
            switch (found[1]) {
                case "ifdef":
                case "ifndef": {
                    const yes = this.macros.has(rest.split(/\s/)[0]) === (found[1] === "ifdef");
                    stack.push({ on: yes, done: yes });
                    break;
                }
                case "if": {
                    const yes = on() && this.test(rest);
                    stack.push({ on: yes, done: yes });
                    break;
                }
                case "elif": {
                    const top = stack[stack.length - 1];
                    top.on = false;
                    top.on = !top.done && this.test(rest);
                    top.done = top.done || top.on;
                    break;
                }
                case "else": {
                    const top = stack[stack.length - 1];
                    top.on = !top.done;
                    top.done = true;
                    break;
                }
                case "endif":
                    stack.pop();
                    break;
                case "define":
                    if (on()) {
                        this.define(rest);
                    }
                    break;
                case "undef":
                    if (on()) {
                        this.macros.delete(rest);
                    }
                    break;
                case "error":
                    if (on()) {
                        throw new Error("#error " + rest);
                    }
            }
        }
        return this.expand(out, new Set());
    }

    define(text) {
        const found = /^(\w+)(\(([^)]*)\))?\s*(.*)$/.exec(text);
        this.macros.set(found[1], {
            params: found[2] === undefined ? null : found[3].split(",").map((name) => name.trim()).filter((name) => name),
            body: tokenize(found[4])
        });
    }

    test(text) {
        const tokens = tokenize(text.replace(/defined\s*\(\s*(\w+)\s*\)|defined\s+(\w+)/g,
            (all, a, b) => this.macros.has(a || b) ? "1" : "0"));
        const plain = this.expand(tokens, new Set()).map((token) => /^[A-Za-z_]/.test(token) ? "0" : token.replace(/u$/, ""));
        return !!new Function("return (" + (plain.join(" ") || "0") + ")")();
    }

    expand(tokens, busy) {
        const out = [];
        for (let i = 0; i < tokens.length; i++) {
            const macro = busy.has(tokens[i]) ? undefined : this.macros.get(tokens[i]);
            if (!macro || macro.params && tokens[i + 1] !== "(") {
                out.push(tokens[i]);
                continue;
            }
            const inside = new Set(busy).add(tokens[i]);
            if (!macro.params) {
                out.push(...this.expand(macro.body, inside));
                continue;
            }
            const args = [[]];
            let depth = 0;
            for (i++; i < tokens.length; i++) {
                const token = tokens[i];
                if (token === "(" && depth++ === 0) {
                    continue;
                }
                if (token === ")" && --depth === 0) {
                    break;
                }
                if (token === "," && depth === 1) {
                    args.push([]);
                } else {
                    args[args.length - 1].push(token);
                }
            }
            const body = [];
            for (const token of macro.body) {
                const at = macro.params.indexOf(token);
                body.push(...(at < 0 ? [token] : this.expand(args[at] || [], busy)));
            }
            out.push(...this.expand(body, inside));
        }
        return out;
    }
}

const TYPES = {
    void: "void", bool: "bool", int: "i32", uint: "u32", float: "f32",
    sampler2D: "sampler2D"
};
for (const [prefix, base] of [["vec", "f32"], ["ivec", "i32"], ["uvec", "u32"], ["bvec", "bool"]]) {
    for (let n = 2; n <= 4; n++) {
        TYPES[prefix + n] = "vec" + n + "<" + base + ">";
    }
}
for (let c = 2; c <= 4; c++) {
    TYPES["mat" + c] = "mat" + c + "x" + c + "<f32>";
    for (let r = 2; r <= 4; r++) {
        TYPES["mat" + c + "x" + r] = "mat" + c + "x" + r + "<f32>";
    }
}

const QUALIFIERS = new Set(["in", "out", "inout", "uniform", "const", "attribute", "varying", "flat", "smooth", "centroid", "highp", "mediump", "lowp", "invariant"]);
const LEVELS = [["||"], ["^^"], ["&&"], ["|"], ["^"], ["&"], ["==", "!="], ["<", ">", "<=", ">="], ["<<", ">>"], ["+", "-"], ["*", "/", "%"]];
const ASSIGN = new Set(["=", "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=", "<<=", ">>="]);
const SAME = new Set(["abs", "sign", "floor", "ceil", "fract", "sqrt", "exp", "log", "exp2", "log2", "sin", "cos", "tan", "asin", "acos", "sinh", "cosh", "tanh", "asinh", "acosh", "atanh", "normalize", "trunc", "round", "radians", "degrees"]);
const SPREAD = new Set(["min", "max", "clamp", "smoothstep", "step", "pow", "mix"]);

function vectorSize(type) {
    return type.startsWith("vec") ? +type[3] : 1;
}

function baseOf(type) {
    const found = /<(\w+)>/.exec(type);
    return found ? found[1] : type;
}

function vectorOf(base, size) {
    return size === 1 ? base : "vec" + size + "<" + base + ">";
}

//ts finna make kms  bro
class Translator {
    constructor(source, vertex) {
        this.vertex = vertex;
        this.tokens = new Preprocessor().run(source);
        this.at = 0;
        this.uniforms = [];
        this.samplers = [];
        this.blocks = [];
        this.inputs = [];
        this.outputs = [];
        this.globals = [];
        this.functions = new Map();
        this.scopes = [new Map()];
        this.code = "";
        this.temp = 0;
        this.before = "";
        this.uses = new Set();
        this.scopes[0].set("gl_Position", { type: "vec4<f32>", name: "gl_position" });
        this.scopes[0].set("gl_FragCoord", { type: "vec4<f32>", name: "gl_frag" });
        this.scopes[0].set("gl_FragDepth", { type: "f32", name: "gl_depth" });
        this.scopes[0].set("gl_FragColor", { type: "vec4<f32>", name: "gl_color" });
        this.scopes[0].set("gl_PointCoord", { type: "vec2<f32>", name: "vec2<f32>(0.5)" });
        this.scopes[0].set("gl_PointSize", { type: "f32", name: "gl_point" });
        this.scopes[0].set("gl_VertexID", { type: "i32", name: "gl_vertex" });
        this.scopes[0].set("gl_InstanceID", { type: "i32", name: "gl_instance" });
        while (this.at < this.tokens.length) {
            this.outside();
        }
    }

    peek(ahead = 0) {
        return this.tokens[this.at + ahead];
    }

    next() {
        return this.tokens[this.at++];
    }

    accept(token) {
        if (this.peek() === token) {
            this.at++;
            return true;
        }
        return false;
    }

    expect(token) {
        if (!this.accept(token)) {
            throw new Error("Expected " + token + " but got " + this.tokens.slice(this.at - 5, this.at + 5).join(" "));
        }
    }

    find(name) {
        for (let i = this.scopes.length - 1; i >= 0; i--) {
            const found = this.scopes[i].get(name);
            if (found) {
                return found;
            }
        }
        throw new Error("Unknown name " + name);
    }

    declare(name, type, code) {
        this.scopes[this.scopes.length - 1].set(name, { type: type, name: code || "x_" + name });
        return code || "x_" + name;
    }

    qualifiers() {
        const found = { location: -1, all: new Set() };
        while (true) {
            if (this.accept("layout")) {
                this.expect("(");
                while (!this.accept(")")) {
                    if (this.next() === "location") {
                        this.expect("=");
                        found.location = parseInt(this.next());
                    }
                }
            } else if (QUALIFIERS.has(this.peek())) {
                found.all.add(this.next());
            } else {
                return found;
            }
        }
    }

    type() {
        const type = TYPES[this.next()];
        if (!type) {
            throw new Error("Unknown type " + this.peek(-1));
        }
        return this.array(type);
    }

    array(type) {
        if (this.accept("[")) {
            const size = this.expression();
            this.expect("]");
            return "array<" + type + ", " + size.code.replace(/[()u]/g, "") + ">";
        }
        return type;
    }

    outside() {
        if (this.accept(";")) {
            return;
        }
        if (this.accept("precision")) {
            this.next();
            this.next();
            this.expect(";");
            return;
        }
        const how = this.qualifiers();
        if (this.accept(";")) {
            return;
        }
        if (how.all.has("uniform") && this.peek(1) === "{") {
            this.block();
            return;
        }
        const type = this.type();
        const name = this.next();
        if (this.peek() === "(") {
            this.func(type, name);
            return;
        }
        this.variable(how, type, name);
        while (this.accept(",")) {
            this.variable(how, type, this.next());
        }
        this.expect(";");
    }

    block() {
        const block = { name: this.next(), members: [] };
        this.expect("{");
        while (!this.accept("}")) {
            this.qualifiers();
            const type = this.type();
            const name = this.next();
            block.members.push({ name: name, type: this.array(type) });
            this.scopes[0].set(name, { type: block.members[block.members.length - 1].type, name: "b_" + block.name + ".x_" + name });
            this.expect(";");
        }
        this.expect(";");
        this.blocks.push(block);
    }

    variable(how, base, name) {
        const type = this.array(base);
        const all = how.all;
        if (all.has("uniform")) {
            if (type === "sampler2D") {
                this.samplers.push(name);
                this.declare(name, type, "t_" + name);
            } else {
                this.uniforms.push({ name: name, type: type });
                this.declare(name, type, "u.x_" + name);
            }
            return;
        }
        const input = all.has("attribute") || all.has("varying") && !this.vertex || all.has("in");
        if (input) {
            this.inputs.push({ name: name, type: type, location: how.location });
        } else if (all.has("varying") || all.has("out")) {
            this.outputs.push({ name: name, type: type, location: how.location });
        }
        const code = this.declare(name, type);
        const value = this.accept("=") ? " = " + this.fit(this.assignment(), type).code : "";
        this.globals.push("var<private> " + code + ": " + type + value + ";");
    }

    func(type, name) {
        this.expect("(");
        const params = [];
        this.scopes.push(new Map());
        while (!this.accept(")")) {
            const how = this.qualifiers();
            if (this.accept("void")) {
                continue;
            }
            const kind = this.type();
            const param = { name: this.next(), type: kind, out: how.all.has("out") || how.all.has("inout") };
            params.push(param);
            this.declare(param.name, kind, param.out ? "(*x_" + param.name + ")" : undefined);
            this.accept(",");
        }
        this.functions.set(name, { type: type, params: params });
        if (this.accept(";")) {
            this.scopes.pop();
            return;
        }
        this.returns = type;
        const list = params.map((each) => each.out ? "x_" + each.name + ": ptr<function, " + each.type + ">" : "p_" + each.name + ": " + each.type);
        const copies = params.filter((each) => !each.out).map((each) => "var x_" + each.name + " = p_" + each.name + ";");
        this.code += "fn f_" + name + "(" + list.join(", ") + ")" + (type === "void" ? "" : " -> " + type) + " {\n"
            + copies.join("\n") + this.body() + "}\n";
        this.scopes.pop();
    }

    body() {
        this.expect("{");
        let code = "\n";
        while (!this.accept("}")) {
            code += this.statement();
        }
        return code;
    }

    scoped(read) {
        this.scopes.push(new Map());
        const code = read();
        this.scopes.pop();
        return code;
    }

    wrapped() {
        return "{" + this.scoped(() => this.peek() === "{" ? this.body() : this.statement()) + "}";
    }

    isType(ahead) {
        const token = this.peek(ahead);
        return TYPES[token] !== undefined && this.peek(ahead + 1) !== "(" && this.peek(ahead + 1) !== "[" || token === "const" || token === "highp" || token === "mediump" || token === "lowp";
    }

    statement() {
        const code = this.read();
        const before = this.before;
        this.before = "";
        return before + code;
    }

    read() {
        if (this.peek() === "{") {
            return "{" + this.scoped(() => this.body()) + "}\n";
        }
        if (this.accept(";")) {
            return "";
        }
        if (this.accept("if")) {
            this.expect("(");
            const test = this.expression();
            this.expect(")");
            let code = "if (" + test.code + ") " + this.wrapped();
            if (this.accept("else")) {
                code += " else " + this.wrapped();
            }
            return code + "\n";
        }
        if (this.accept("for")) {
            return this.scoped(() => {
                this.expect("(");
                const first = this.peek() === ";" ? "" : this.isType(0) ? this.local() : this.simple();
                this.expect(";");
                const test = this.peek() === ";" ? { code: "true" } : this.expression();
                this.expect(";");
                const step = this.peek() === ")" ? "" : this.simple();
                this.expect(")");
                return "{" + (first && first + ";") + "\nfor (; " + test.code + "; " + step + ") " + this.wrapped() + "}\n";
            });
        }
        if (this.accept("while")) {
            this.expect("(");
            const test = this.expression();
            this.expect(")");
            return "while (" + test.code + ") " + this.wrapped() + "\n";
        }
        if (this.accept("return")) {
            const value = this.peek() === ";" ? "" : " " + this.fit(this.expression(), this.returns).code;
            this.expect(";");
            return "return" + value + ";\n";
        }
        for (const word of ["break", "continue", "discard"]) {
            if (this.accept(word)) {
                this.expect(";");
                return word + ";\n";
            }
        }
        const code = this.isType(0) ? this.local() : this.simple();
        this.expect(";");
        return code + ";\n";
    }

    local() {
        this.qualifiers();
        const base = this.type();
        const parts = [];
        do {
            const name = this.next();
            const type = this.array(base);
            const value = this.accept("=") ? " = " + this.fit(this.assignment(), type).code : "";
            parts.push("var " + this.declare(name, type) + ": " + type + value);
        } while (this.accept(","));
        return parts.join(";\n");
    }

    simple() {
        const parts = [];
        do {
            if (this.peek() === "++" || this.peek() === "--") {
                const step = this.next()[0];
                const target = this.unary();
                parts.push(target.code + " " + step + "= " + (target.type === "f32" ? "1.0" : "1"));
                continue;
            }
            const start = this.at;
            const target = this.unary();
            if (this.peek() === "++" || this.peek() === "--") {
                parts.push(target.code + " " + this.next()[0] + "= " + (target.type === "f32" ? "1.0" : "1"));
            } else if (ASSIGN.has(this.peek())) {
                parts.push(this.assign(target, this.next(), this.assignment()));
            } else {
                this.at = start;
                const value = this.expression();
                parts.push((value.type === "void" ? "" : "_ = ") + value.code);
            }
        } while (this.accept(","));
        return parts.join(";\n");
    }

    assign(target, sign, value) {
        if (sign !== "=") {
            value = this.binary(target, sign.slice(0, -1), value);
        }
        value = this.fit(value, target.type);
        if (target.swizzle && target.swizzle.length > 1) {
            const temp = "t" + this.temp++;
            const set = [...target.swizzle].map((part, i) => target.of + "." + part + " = " + temp + "." + "xyzw"[i]);
            return "let " + temp + " = " + value.code + ";\n" + set.join(";\n");
        }
        return target.code + " = " + value.code;
    }

    expression() {
        let value = this.assignment();
        while (this.accept(",")) {
            value = this.assignment();
        }
        return value;
    }

    assignment() {
        const test = this.levels(0);
        if (ASSIGN.has(this.peek())) {
            this.before += this.assign(test, this.next(), this.assignment()) + ";\n";
            return test;
        }
        if (!this.accept("?")) {
            return test;
        }
        let yes = this.assignment();
        this.expect(":");
        let no = this.assignment();
        const type = vectorSize(yes.type) >= vectorSize(no.type) ? yes.type : no.type;
        yes = this.fit(yes, type);
        no = this.fit(no, type);
        return { type: type, code: "select(" + no.code + ", " + yes.code + ", " + test.code + ")" };
    }

    levels(level) {
        if (level === LEVELS.length) {
            return this.unary();
        }
        let left = this.levels(level + 1);
        while (LEVELS[level].includes(this.peek())) {
            left = this.binary(left, this.next(), this.levels(level + 1));
        }
        return left;
    }

    binary(left, sign, right) {
        let type = left.type;
        if (["==", "!=", "<", ">", "<=", ">=", "&&", "||", "^^"].includes(sign)) {
            right = this.fit(right, left.type);
            let code = "(" + left.code + " " + (sign === "^^" ? "!=" : sign) + " " + right.code + ")";
            if (vectorSize(left.type) > 1) {
                code = (sign === "==" ? "all" : "any") + code;
            }
            return { type: "bool", code: code };
        }
        if (sign === "<<" || sign === ">>") {
            const shift = vectorOf("u32", vectorSize(left.type));
            return { type: type, code: "(" + left.code + " " + sign + " " + shift + "(" + right.code + "))" };
        }
        const a = /^mat(\d)x(\d)/.exec(left.type);
        const b = /^mat(\d)x(\d)/.exec(right.type);
        if (sign === "*" && (a || b)) {
            if (a && b) {
                type = "mat" + b[1] + "x" + a[2] + "<f32>";
            } else if (a) {
                type = right.type === "f32" ? left.type : "vec" + a[2] + "<f32>";
            } else {
                type = left.type === "f32" ? right.type : "vec" + b[1] + "<f32>";
            }
        } else if (vectorSize(right.type) > vectorSize(left.type) || b) {
            type = right.type;
        }
        return { type: type, code: "(" + left.code + " " + sign + " " + right.code + ")" };
    }

    fit(value, type) {
        if (value.type === type || type.startsWith("array")) {
            return value;
        }
        return { type: type, code: type + "(" + value.code + ")" };
    }

    unary() {
        if (this.accept("+")) {
            return this.unary();
        }
        for (const sign of ["-", "!", "~"]) {
            if (this.accept(sign)) {
                const value = this.unary();
                return { type: value.type, code: "(" + sign + value.code + ")" };
            }
        }
        let value = this.primary();
        while (true) {
            if (this.accept("[")) {
                const index = this.expression();
                this.expect("]");
                const found = /^mat\dx(\d)/.exec(value.type);
                const inner = /^array<(.*), \d+>$/.exec(value.type);
                value = {
                    type: found ? "vec" + found[1] + "<f32>" : inner ? inner[1] : baseOf(value.type),
                    code: value.code + "[" + index.code + "]"
                };
            } else if (this.accept(".")) {
                const parts = this.next().replace(/[rs]/g, "x").replace(/[gt]/g, "y").replace(/[bp]/g, "z").replace(/[aq]/g, "w");
                value = { type: vectorOf(baseOf(value.type), parts.length), code: value.code + "." + parts, of: value.code, swizzle: parts };
            } else {
                return value;
            }
        }
    }

    primary() {
        const token = this.next();
        if (token === "(") {
            const value = this.expression();
            this.expect(")");
            return { type: value.type, code: "(" + value.code + ")" };
        }
        if (/^[\d.]/.test(token)) {
            if (/^(0x[0-9a-fA-F]+|\d+)u?$/.test(token)) {
                return { type: token.endsWith("u") ? "u32" : "i32", code: token };
            }
            return { type: "f32", code: (token.startsWith(".") ? "0" : "") + (/[.eE]$/.test(token) ? token + "0" : token) };
        }
        if (token === "true" || token === "false") {
            return { type: "bool", code: token };
        }
        if (this.peek() === "(") {
            return this.call(token);
        }
        const found = this.find(token);
        if (token.startsWith("gl_")) {
            this.uses.add(token);
        }
        return { type: found.type, code: found.name };
    }

    //wgsl renamed every function for no reason im crine
    call(name) {
        this.expect("(");
        const args = [];
        while (!this.accept(")")) {
            args.push(this.assignment());
            this.accept(",");
        }
        const own = this.functions.get(name);
        if (own) {
            const list = args.map((each, i) => own.params[i].out ? "&" + each.code : this.fit(each, own.params[i].type).code);
            return { type: own.type, code: "f_" + name + "(" + list.join(", ") + ")" };
        }
        if (TYPES[name]) {
            return this.construct(TYPES[name], args);
        }
        const list = args.map((each) => each.code);
        const first = args[0];
        const size = Math.max(...args.map((each) => vectorSize(each.type)));
        const plain = (type, code) => ({ type: type, code: code + "(" + list.join(", ") + ")" });
        if (SAME.has(name)) {
            return plain(first.type, name);
        }
        if (SPREAD.has(name)) {
            const type = vectorOf(args.map((each) => baseOf(each.type)).includes("f32") ? "f32" : baseOf(first.type), size);
            return { type: type, code: name + "(" + args.map((each) => this.fit(each, type).code).join(", ") + ")" };
        }
        switch (name) {
            case "texture":
            case "texture2D":
            case "textureLod":
            case "texture2DLodEXT": {
                const lod = name === "textureLod" || name === "texture2DLodEXT";
                const image = first.code + ", " + first.code.replace("t_", "s_") + ", " + args[1].code;
                if (lod || this.vertex) {
                    return { type: "vec4<f32>", code: "textureSampleLevel(" + image + ", " + (lod ? args[2].code : "0.0") + ")" };
                }
                return { type: "vec4<f32>", code: args[2] ? "textureSampleBias(" + image + ", " + args[2].code + ")" : "textureSample(" + image + ")" };
            }
            case "texelFetch":
                return plain("vec4<f32>", "textureLoad");
            case "textureSize":
                return { type: "vec2<i32>", code: "vec2<i32>(textureDimensions(" + list.join(", ") + "))" };
            case "mod":
                return { type: vectorOf("f32", size), code: "(" + list[0] + " - " + list[1] + " * floor(" + list[0] + " / " + list[1] + "))" };
            case "atan":
                return plain(first.type, args.length === 2 ? "atan2" : "atan");
            case "inversesqrt":
                return plain(first.type, "inverseSqrt");
            case "length":
            case "distance":
            case "dot":
            case "determinant":
                return plain("f32", name);
            case "cross":
                return plain("vec3<f32>", name);
            case "reflect":
            case "refract":
                return plain(first.type, name);
            case "transpose":
                return plain(first.type, name);
            case "dFdx":
                return plain(first.type, "dpdx");
            case "dFdy":
                return plain(first.type, "dpdy");
            case "fwidth":
                return plain(first.type, "fwidth");
            case "any":
            case "all":
                return plain("bool", name);
            case "lessThan":
            case "lessThanEqual":
            case "greaterThan":
            case "greaterThanEqual":
            case "equal":
            case "notEqual": {
                const sign = { lessThan: "<", lessThanEqual: "<=", greaterThan: ">", greaterThanEqual: ">=", equal: "==", notEqual: "!=" }[name];
                return { type: vectorOf("bool", size), code: "(" + list[0] + " " + sign + " " + list[1] + ")" };
            }
        }
        throw new Error("Unknown function " + name);
    }

    construct(type, args) {
        const list = args.map((each) => each.code).join(", ");
        const size = vectorSize(type);
        const to = /^mat(\d)x(\d)/.exec(type);
        const from = args.length === 1 && /^mat(\d)x(\d)/.exec(args[0].type);
        if (to && from) {
            const parts = [];
            for (let i = 0; i < to[1]; i++) {
                parts.push(args[0].code + "[" + i + "]." + "xyzw".slice(0, to[2]));
            }
            return { type: type, code: type + "(" + parts.join(", ") + ")" };
        }
        if (to && args.length === 1) {
            const parts = [];
            for (let c = 0; c < to[1]; c++) {
                for (let r = 0; r < to[2]; r++) {
                    parts.push(c === r ? list : "0.0");
                }
            }
            return { type: type, code: type + "(" + parts.join(", ") + ")" };
        }
        if (args.length === 1 && vectorSize(args[0].type) > size) {
            return { type: type, code: type + "(" + list + "." + "xyzw".slice(0, size) + ")" };
        }
        const base = baseOf(type);
        const parts = args.map((each) => baseOf(each.type) === base || args.length === 1 ? each.code
            : vectorOf(base, vectorSize(each.type)) + "(" + each.code + ")");
        return { type: type, code: type + "(" + parts.join(", ") + ")" };
    }
}

//vec3 is 12 but also 16
function layoutOf(type) {
    const array = /^array<(.*), (\d+)>$/.exec(type);
    if (array) {
        const inner = layoutOf(array[1]);
        const step = Math.ceil(inner.size / 16) * 16;
        return { align: 16, size: step * array[2], step: step };
    }
    const matrix = /^mat(\d)x(\d)/.exec(type);
    if (matrix) {
        const align = matrix[2] === "2" ? 8 : 16;
        return { align: align, size: matrix[1] * align, columns: +matrix[1], rows: +matrix[2] };
    }
    const size = vectorSize(type);
    return { align: size === 1 ? 4 : size === 2 ? 8 : 16, size: size * 4 };
}

function linkShaders(vertex, fragment) {
    const uniforms = new Map();
    let end = 0;
    for (const each of [...vertex.uniforms, ...fragment.uniforms]) {
        if (uniforms.has(each.name)) {
            continue;
        }
        const layout = layoutOf(each.type);
        const offset = Math.ceil(end / layout.align) * layout.align;
        uniforms.set(each.name, Object.assign({ name: each.name, type: each.type, offset: offset }, layout));
        end = offset + layout.size;
    }

    const samplers = [...new Set([...vertex.samplers, ...fragment.samplers])];
    const blocks = [];
    for (const block of [...vertex.blocks, ...fragment.blocks]) {
        if (!blocks.some((each) => each.name === block.name)) {
            blocks.push(block);
        }
    }

    let shared = "diagnostic(off, derivative_uniformity);\n";
    if (uniforms.size) {
        shared += "struct Uniforms {\n" + [...uniforms.values()].map((each) => "x_" + each.name + ": " + each.type + ",\n").join("")
            + "}\n@group(0) @binding(0) var<uniform> u: Uniforms;\n";
    }
    samplers.forEach((name, i) => {
        shared += "@group(1) @binding(" + i * 2 + ") var t_" + name + ": texture_2d<f32>;\n@group(1) @binding(" + (i * 2 + 1) + ") var s_" + name + ": sampler;\n";
    });
    blocks.forEach((block, i) => {
        shared += "struct Block" + i + " {\n" + block.members.map((each) => "x_" + each.name + ": " + each.type + ",\n").join("")
            + "}\n@group(2) @binding(" + i + ") var<uniform> b_" + block.name + ": Block" + i + ";\n";
    });

    const varyings = fragment.inputs.map((each, i) => {
        const flat = baseOf(each.type) === "f32" ? "" : "@interpolate(flat, either) ";
        return { name: each.name, code: "@location(" + i + ") " + flat + "x_" + each.name + ": " + each.type + ",\n" };
    });
    const passed = "struct Passed {\n@builtin(position) gl_position: vec4<f32>,\n" + varyings.map((each) => each.code).join("") + "}\n";

    const taken = new Set(vertex.inputs.map((each) => each.location));
    let free = 0;
    for (const each of vertex.inputs) {
        if (each.location < 0) {
            while (taken.has(free)) {
                free++;
            }
            each.location = free;
            taken.add(free);
        }
    }

    const vertexCode = (kinds, pull) => {
        let code = shared + passed + "var<private> gl_position: vec4<f32>;\nvar<private> gl_vertex: i32;\nvar<private> gl_point: f32;\nvar<private> gl_instance: i32;\n"
            + vertex.globals.join("\n") + "\n" + vertex.code + (pull ? pull.globals : "") + "struct Vertex {\n@builtin(vertex_index) vertex: u32,\n@builtin(instance_index) instance: u32,\n";
        for (const each of pull ? [] : vertex.inputs) {
            code += "@location(" + each.location + ") x_" + each.name + ": " + vectorOf(kinds[each.location] || baseOf(each.type), vectorSize(each.type)) + ",\n";
        }
        code += "}\n@vertex fn main(input: Vertex) -> Passed {\ngl_vertex = i32(input.vertex);\ngl_instance = i32(input.instance);\n";
        if (pull) {
            code += "let vertex = input.vertex;\nlet instance = input.instance;\n" + pull.code;
        }
        for (const each of pull ? [] : vertex.inputs) {
            code += "x_" + each.name + " = " + each.type + "(input.x_" + each.name + ");\n";
        }
        code += "f_main();\nvar output: Passed;\ngl_position.z = (gl_position.z + gl_position.w) * 0.5;\ngl_position.y = -gl_position.y;\noutput.gl_position = gl_position;\n";
        for (const each of varyings) {
            code += "output.x_" + each.name + " = x_" + each.name + ";\n";
        }
        return code + "return output;\n}\n";
    };

    const colors = fragment.uses.has("gl_FragColor") ? [{ name: "gl_color", location: 0 }]
        : fragment.outputs.map((each) => ({ name: "x_" + each.name, location: Math.max(0, each.location) }));
    const depth = fragment.uses.has("gl_FragDepth");
    let fragmentCode = shared + passed + "var<private> gl_frag: vec4<f32>;\nvar<private> gl_depth: f32;\nvar<private> gl_color: vec4<f32>;\n"
        + fragment.globals.join("\n") + "\n" + fragment.code + "struct Result {\n"
        + colors.map((each) => "@location(" + each.location + ") color" + each.location + ": vec4<f32>,\n").join("")
        + (depth ? "@builtin(frag_depth) depth: f32,\n" : "") + "}\n@fragment fn main(input: Passed) -> Result {\ngl_frag = input.gl_position;\n"
        + fragment.inputs.map((each) => "x_" + each.name + " = input.x_" + each.name + ";\n").join("") + "f_main();\nvar result: Result;\n"
        + colors.map((each) => "result.color" + each.location + " = " + each.name + ";\n").join("")
        + (depth ? "result.depth = gl_depth;\n" : "") + "return result;\n}\n";

    return {
        uniforms: uniforms,
        size: Math.ceil(end / 16) * 16,
        samplers: samplers,
        blocks: blocks,
        inputs: vertex.inputs,
        colors: colors.length,
        vertexCode: vertexCode,
        fragmentCode: fragmentCode
    };
}

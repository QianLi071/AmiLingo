import { buildLoginUrl, isLoginPath } from "./authRedirect";
import { formatDate, formatDateTime, formatError } from "./formatError";

describe("formatError", () => {
  test("401 提示重新登录", () => {
    expect(formatError({ status: 401 }, "fallback")).toContain("登录");
  });

  test("优先展示服务端消息", () => {
    expect(formatError({ status: 400, message: "名额已满" }, "fallback")).toBe("名额已满");
  });

  test("无消息时使用兜底文案", () => {
    expect(formatError({}, "加载失败")).toBe("加载失败");
  });
});

describe("buildLoginUrl / isLoginPath", () => {
  test("回跳地址会被编码", () => {
    expect(buildLoginUrl("/contest-app/#/competitions")).toBe(
      `/login?redirect=${encodeURIComponent("/contest-app/#/competitions")}`
    );
  });

  test("能识别登录页，避免重复跳转", () => {
    expect(isLoginPath("/login")).toBe(true);
    expect(isLoginPath("/contest-app/")).toBe(false);
  });
});

describe("formatDate", () => {
  test("空值显示占位符", () => {
    expect(formatDate(null)).toBe("—");
  });

  test("合法日期本地化显示", () => {
    expect(formatDate("2027-01-15")).toMatch(/2027/);
  });

  test("非法日期原样返回", () => {
    expect(formatDate("not-a-date")).toBe("not-a-date");
  });

  test("日期时间空值显示占位符", () => {
    expect(formatDateTime("")).toBe("—");
  });
});
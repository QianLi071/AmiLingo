import { contestApi } from "./api";

describe("contestApi", () => {
  const originalFetch = global.fetch;

  afterEach(() => {
    global.fetch = originalFetch;
    jest.restoreAllMocks();
  });

  test("unwraps ApiResponse.data on success", async () => {
    global.fetch = jest.fn().mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ success: true, data: { role: "STUDENT" } }),
    });

    await expect(contestApi.profile()).resolves.toEqual({ role: "STUDENT" });
    expect(global.fetch).toHaveBeenCalledWith(
      "/api/v1/contest/profile",
      expect.objectContaining({ method: "GET" })
    );
  });

  test("throws the server message on business failure", async () => {
    global.fetch = jest.fn().mockResolvedValue({
      ok: false,
      status: 400,
      json: async () => ({ success: false, message: "Registration is full" }),
    });

    await expect(contestApi.register("9")).rejects.toThrow("Registration is full");
  });
});
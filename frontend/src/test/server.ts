import { setupServer } from "msw/node";
import { authHandlers } from "./handlers";

/** 组件测试（L4）共用的 MSW 服务端：用例经 `server.use` 覆盖单个接口的响应 */
export const server = setupServer(...authHandlers);

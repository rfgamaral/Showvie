export default {
  async email(message, env) {
    const raw = await new Response(message.raw).text();
    await message.forward(env.FORWARD_TO);
    // Keeps the latest message so automated tests can read MDBList's sign-in codes
    await env.INBOX.put("latest", raw, { expirationTtl: 86400 });
  },
};
